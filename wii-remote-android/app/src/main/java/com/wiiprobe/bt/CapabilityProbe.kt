package com.wiiprobe.bt

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.wiiprobe.log.LogStore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/** How a check came out. */
enum class Verdict { YES, NO, UNKNOWN }

/** One line of the Diagnostics screen. */
data class Finding(
    val title: String,
    val verdict: Verdict,
    val detail: String,
)

/**
 * Checks what this phone, this Android build and this app are allowed to do.
 *
 * Nothing here changes any setting. Each check reports a fact, and the result
 * goes in the log as well as on the screen. These findings are what the app
 * uses to tell the user why a step cannot work, instead of failing quietly.
 */
class CapabilityProbe(
    private val context: Context,
    private val adapter: BluetoothAdapter?,
) {

    fun run(): List<Finding> {
        val findings = mutableListOf<Finding>()
        findings += phoneAndBuild()
        findings += appTarget()
        findings += permissions()
        findings += publicL2capApi()
        findings += setPinStatus()
        findings += hiddenApiVisibility()
        findings += socketTypeField()
        findings += hiddenDeviceMethods()
        findings += hidHostProfile()
        findings += kernelWiimoteDriver()
        findings += shizuku()
        findings += localAddress()
        findings.forEach { LogStore.info(TAG, "${it.verdict}: ${it.title} - ${it.detail}") }
        return findings
    }

    private fun phoneAndBuild(): Finding {
        val oneUi = systemProperty("ro.build.version.oneui")
        val detail = buildString {
            append("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} ")
            append("(API ${Build.VERSION.SDK_INT})")
            if (!oneUi.isNullOrBlank()) append(", One UI build code $oneUi")
            append(", build ${Build.DISPLAY}")
        }
        return Finding("Phone and Android build", Verdict.YES, detail)
    }

    private fun appTarget(): Finding {
        val target = context.applicationInfo.targetSdkVersion
        return Finding(
            title = "This app targets API $target",
            verdict = Verdict.YES,
            detail = if (target >= 28) {
                "An app that targets API 28 or more cannot reach any hidden member that the " +
                    "runtime puts on a \"max-target\" list. Install the legacy flavour, which " +
                    "targets API 27, to test the wider set."
            } else {
                "This is the legacy flavour. The runtime allows hidden members marked " +
                    "max-target-o, which is where the classic L2CAP socket sits on many builds."
            },
        )
    }

    private fun permissions(): Finding {
        val wanted = buildList {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add("android.permission.BLUETOOTH_PRIVILEGED")
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT <= 30) {
                add("android.permission.BLUETOOTH")
                add("android.permission.BLUETOOTH_ADMIN")
            }
        }
        val results = wanted.map { name ->
            val granted = context.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
            "${name.substringAfterLast('.')}=${if (granted) "granted" else "denied"}"
        }
        val privilegedGranted =
            context.checkSelfPermission("android.permission.BLUETOOTH_PRIVILEGED") ==
                PackageManager.PERMISSION_GRANTED
        return Finding(
            title = "Permissions",
            verdict = if (privilegedGranted) Verdict.YES else Verdict.NO,
            detail = results.joinToString(", ") + ". " +
                if (privilegedGranted) {
                    "BLUETOOTH_PRIVILEGED is granted, so this build is a system app and the " +
                        "HID host route is open."
                } else {
                    "BLUETOOTH_PRIVILEGED is denied, as expected for an app installed from a " +
                        "file. BluetoothHidHost.connect() needs it."
                },
        )
    }

    private fun publicL2capApi(): Finding {
        val hasChannel = runCatching {
            BluetoothDevice::class.java.getMethod("createInsecureL2capChannel", Int::class.javaPrimitiveType)
        }.isSuccess
        return Finding(
            title = "Public L2CAP methods",
            verdict = if (hasChannel) Verdict.YES else Verdict.NO,
            detail = if (hasChannel) {
                "createL2capChannel and createInsecureL2capChannel are here. They were made for " +
                    "Bluetooth Low Energy channels, so they normally cannot reach a Wii Remote, " +
                    "which has no low-energy radio. The app still tries them first, and from " +
                    "API 37 it can read the socket back with getConnectionType() and report " +
                    "which kind of channel the stack really built."
            } else {
                "The public L2CAP methods are missing. They need Android 10 or later."
            },
        )
    }

    /**
     * API 37 marks setPin(byte[]) deprecated and names setPin(String) as the
     * replacement. There is no setPin(String) in the public SDK, so the
     * deprecated method is still the only public way to answer a PIN request.
     */
    private fun setPinStatus(): Finding {
        val bytesForm = runCatching {
            BluetoothDevice::class.java.getMethod("setPin", ByteArray::class.java)
        }.isSuccess
        val stringForm = runCatching {
            BluetoothDevice::class.java.getMethod("setPin", String::class.java)
        }.isSuccess
        return Finding(
            title = "setPin on this build",
            verdict = if (bytesForm || stringForm) Verdict.YES else Verdict.NO,
            detail = "setPin(byte[])=${if (bytesForm) "there" else "missing"}, " +
                "setPin(String)=${if (stringForm) "there" else "missing"}. " +
                "API 37 deprecated the byte[] form and points at a String form that is not in " +
                "the public SDK, so the app uses the byte[] form, which is also the only one " +
                "that can carry a byte above 0x7F without a character-set conversion.",
        )
    }

    private fun hiddenApiVisibility(): Finding {
        val ctors = runCatching { BluetoothSocket::class.java.declaredConstructors.size }.getOrNull()
        val usable = runCatching {
            BluetoothSocket::class.java.declaredConstructors.count { c ->
                c.parameterTypes.any { it == BluetoothDevice::class.java }
            }
        }.getOrNull() ?: 0
        return Finding(
            title = "Hidden BluetoothSocket constructors",
            verdict = if (usable > 0) Verdict.YES else Verdict.NO,
            detail = "Reflection can see ${ctors ?: "?"} constructor(s), and $usable of them take " +
                "a BluetoothDevice. The runtime removes blocked members from this list, so a " +
                "count of 0 means the direct L2CAP route is shut on this build.",
        )
    }

    private fun socketTypeField(): Finding {
        val result = runCatching {
            val field = BluetoothSocket::class.java.getDeclaredField("mType")
            field.isAccessible = true
            field.name
        }
        // The value itself is no longer a secret: BluetoothSocket.TYPE_L2CAP
        // became public in API 37, and it is 3. Only the private field that
        // holds a socket's own type still needs reflection.
        val known = "The classic L2CAP type is ${BluetoothSocket.TYPE_L2CAP} and the low-energy " +
            "type is ${BluetoothSocket.TYPE_LE}; both constants are public from API 37."
        return Finding(
            title = "Socket type field mType",
            verdict = if (result.isSuccess) Verdict.YES else Verdict.NO,
            detail = if (result.isSuccess) {
                "The field is reachable, so the app can change a low-energy socket into a " +
                    "classic one before it connects. $known"
            } else {
                "The field is blocked: " +
                    "${result.exceptionOrNull()?.let { LogStore.describe(it) }}. $known"
            },
        )
    }

    private fun hiddenDeviceMethods(): Finding {
        val names = listOf("createL2capSocket", "createInsecureL2capSocket", "setPin", "removeBond")
        val detail = names.joinToString(", ") { name ->
            val found = BluetoothDevice::class.java.declaredMethods.any { it.name == name }
            "$name=${if (found) "visible" else "hidden"}"
        }
        val anyL2cap = BluetoothDevice::class.java.declaredMethods.any {
            it.name == "createL2capSocket" || it.name == "createInsecureL2capSocket"
        }
        return Finding(
            title = "Hidden BluetoothDevice methods",
            verdict = if (anyL2cap) Verdict.YES else Verdict.NO,
            detail = "$detail. Recent Android builds no longer carry the two createL2capSocket " +
                "methods, so a modern phone normally reports both as hidden.",
        )
    }

    /**
     * Tries to get the HID host profile. The class is a system API and the
     * profile number is not in the SDK, so the app asks by number.
     */
    private fun hidHostProfile(): Finding {
        val a = adapter ?: return Finding(
            "HID host profile", Verdict.UNKNOWN, "No Bluetooth adapter.",
        )
        return try {
            val listener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
                    LogStore.info(TAG, "The HID host proxy arrived: ${proxy?.javaClass?.name}.")
                }

                override fun onServiceDisconnected(profile: Int) = Unit
            }
            val asked = a.getProfileProxy(context, listener, PROFILE_HID_HOST)
            Finding(
                title = "HID host profile (BluetoothHidHost)",
                verdict = if (asked) Verdict.UNKNOWN else Verdict.NO,
                detail = if (asked) {
                    "getProfileProxy() accepted the request for profile $PROFILE_HID_HOST. Even " +
                        "with a proxy in hand, connect() still needs BLUETOOTH_PRIVILEGED, so " +
                        "the call is expected to be refused."
                } else {
                    "getProfileProxy() refused profile $PROFILE_HID_HOST. The app cannot drive " +
                        "the system HID host."
                },
            )
        } catch (t: Throwable) {
            Finding(
                title = "HID host profile (BluetoothHidHost)",
                verdict = Verdict.NO,
                detail = "getProfileProxy() threw: ${LogStore.describe(t)}",
            )
        }
    }

    /**
     * Looks for the kernel driver that understands a Wii Remote. Without it,
     * a remote that the system pairs sends nothing an app can read.
     */
    private fun kernelWiimoteDriver(): Finding {
        val driverDir = File("/sys/bus/hid/drivers/wiimote")
        val moduleDir = File("/sys/module/hid_wiimote")
        val present = driverDir.exists() || moduleDir.exists()

        // Each device the driver has taken appears as a link inside the
        // driver's own folder, named like 0005:057E:0306.0001. An empty
        // folder means the driver is loaded and has taken nothing.
        val bound = runCatching {
            driverDir.list()?.filter { it.contains(":") }?.toList() ?: emptyList()
        }.getOrDefault(emptyList())

        val notes = buildString {
            append("/sys/bus/hid/drivers/wiimote: ${if (driverDir.exists()) "there" else "not there"}; ")
            append("/sys/module/hid_wiimote: ${if (moduleDir.exists()) "there" else "not there"}; ")
            append(
                when {
                    bound.isNotEmpty() -> "the driver has taken ${bound.size} device(s): ${bound.joinToString()}"
                    driverDir.exists() -> "the driver has taken no device yet"
                    else -> "nothing to take a device"
                },
            )
        }

        return Finding(
            title = "Kernel driver hid-wiimote",
            verdict = when {
                bound.isNotEmpty() -> Verdict.YES
                present -> Verdict.UNKNOWN
                else -> Verdict.NO
            },
            detail = notes + ". " + when {
                bound.isNotEmpty() ->
                    "The kernel has taken the remote. Its buttons should arrive as ordinary " +
                        "controller events, with no hidden method anywhere."
                present ->
                    "The driver is in this kernel, which is unusual and good news. It has not " +
                        "taken the remote yet. Pair the remote and leave it paired: Android " +
                        "connects a paired HID device by itself, and the driver binds then."
                else ->
                    "No sign of the driver. Most phone kernels leave it out, and /sys is partly " +
                        "closed to apps, so this check cannot be certain."
            },
        )
    }

    /** Looks for Shizuku, which can give an app shell-level rights with no root. */
    private fun shizuku(): Finding {
        val packages = listOf("moe.shizuku.privileged.api", "moe.shizuku.redirectstorage")
        val installed = packages.filter { name ->
            runCatching { context.packageManager.getPackageInfo(name, 0) }.isSuccess
        }
        return Finding(
            title = "Shizuku",
            verdict = if (installed.isEmpty()) Verdict.NO else Verdict.YES,
            detail = if (installed.isEmpty()) {
                "Shizuku is not installed. Shizuku gives an app the rights of the ADB shell " +
                    "without root, which other projects use to drive the system HID host. This " +
                    "app does not use it; see the notes in docs/ANDROID_BLUETOOTH_RESTRICTIONS.md."
            } else {
                "Installed: ${installed.joinToString()}. This app does not use it yet."
            },
        )
    }

    @SuppressLint("MissingPermission")
    private fun localAddress(): Finding {
        val value = runCatching { adapter?.address }.getOrNull()
        val placeholder = value == WiiPin.ANDROID_PLACEHOLDER_ADDRESS
        return Finding(
            title = "This phone's Bluetooth address",
            verdict = if (placeholder || value == null) Verdict.NO else Verdict.YES,
            detail = if (placeholder) {
                "getAddress() returns the placeholder $value. Android 6 and later hide the real " +
                    "address, so a SYNC-button pair needs the address typed by hand."
            } else {
                "getAddress() returns ${value ?: "nothing"}."
            },
        )
    }

    /**
     * Asks the system HID host to connect the remote. This needs
     * BLUETOOTH_PRIVILEGED, so it is expected to fail; the app runs it to put
     * the exact refusal in the log instead of a guess.
     */
    suspend fun tryHidHostConnect(device: BluetoothDevice): String {
        val a = adapter ?: return "No Bluetooth adapter."
        val proxy = withTimeoutOrNull(4000) {
            suspendCancellableCoroutine { cont ->
                val listener = object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(profile: Int, p: BluetoothProfile?) {
                        if (cont.isActive) cont.resume(p)
                    }

                    override fun onServiceDisconnected(profile: Int) = Unit
                }
                val asked = runCatching { a.getProfileProxy(context, listener, PROFILE_HID_HOST) }
                    .getOrDefault(false)
                if (!asked && cont.isActive) cont.resume(null)
            }
        }
        if (proxy == null) {
            val message = "The system did not give the app an HID host proxy within 4 seconds."
            LogStore.fail(TAG, message)
            return message
        }
        LogStore.info(TAG, "Got an HID host proxy: ${proxy.javaClass.name}. Looking for connect().")

        // Which methods the runtime is willing to show at all. A short list
        // means the non-SDK rules are hiding the rest, and that is the answer.
        val visible = runCatching {
            proxy.javaClass.declaredMethods.map { it.name }.distinct().sorted()
        }.getOrDefault(emptyList())
        LogStore.info(
            TAG,
            "Reflection can see ${visible.size} method(s) on ${proxy.javaClass.simpleName}: " +
                visible.joinToString(", ").take(400),
        )

        // getMethod only returns public methods the runtime does not hide.
        // getDeclaredMethod can reach more on a build with looser rules.
        val finders = listOf<Pair<String, () -> java.lang.reflect.Method>>(
            "getMethod" to { proxy.javaClass.getMethod("connect", BluetoothDevice::class.java) },
            "getDeclaredMethod" to {
                proxy.javaClass.getDeclaredMethod("connect", BluetoothDevice::class.java)
            },
            "scan of declaredMethods" to {
                proxy.javaClass.declaredMethods.first {
                    it.name == "connect" && it.parameterTypes.size == 1 &&
                        it.parameterTypes[0] == BluetoothDevice::class.java
                }
            },
        )

        val problems = mutableListOf<String>()
        for ((how, find) in finders) {
            try {
                val method = find()
                method.isAccessible = true
                val result = method.invoke(proxy, device)
                val message = "BluetoothHidHost.connect() found by $how returned $result."
                LogStore.good(TAG, message)
                return message
            } catch (t: Throwable) {
                problems += "$how -> ${LogStore.describe(t)}"
                LogStore.trace(TAG, "connect() by $how failed: ${LogStore.describe(t)}")
            }
        }

        val message = "No way of calling BluetoothHidHost.connect() worked. " +
            problems.joinToString(" | ")
        LogStore.fail(TAG, message)
        return message
    }

    private fun systemProperty(key: String): String? = runCatching {
        val cls = Class.forName("android.os.SystemProperties")
        cls.getMethod("get", String::class.java).invoke(null, key) as? String
    }.getOrNull()

    private companion object {
        const val TAG = "Probe"

        /**
         * BluetoothProfile.HID_HOST. The constant is not in the SDK, because
         * the whole profile is for system apps.
         */
        const val PROFILE_HID_HOST = 4
    }
}
