# Can an Android app connect a Wii Remote? What the APIs allow in 2026

This document records what the Android Bluetooth APIs let an installed app
do, and what they do not. The app in this folder measures each point on the
phone you run it on, and the Checks screen shows the result.

Read the last section first if you only want the short answer.

---

## 1. How a Wii Remote pairs

The original Wii Remote is `Nintendo RVL-CNT-01`. It is a Bluetooth 2.0
HID device. It has no Bluetooth Low Energy radio. It uses old "legacy"
pairing with a PIN.

The PIN is six raw bytes. It is a Bluetooth address written in reverse byte
order. Which address depends on the button you press:

| Pairing mode | The PIN is the address of | Keeps the key? |
|---|---|---|
| Red SYNC button under the battery cover | **the host**, which is the phone | yes, until the remote drops it |
| Buttons 1 and 2 together | **the Wii Remote itself** | no, lost at power off |

Many web pages state this the other way round. The table above agrees with
the WiiBrew wiki and with the BlueZ `wiimote` plugin, which copies the
adapter address into the PIN buffer for a SYNC-button pair. BlueZ keeps an
address in a `bdaddr_t`, which holds the bytes in reverse of the printed
order, so "the binary address in reverse" and "the raw `bdaddr_t`" mean the
same six bytes.

Example. A phone with the address `11:22:33:44:55:66` gives the PIN
`66 55 44 33 22 11` for a SYNC-button pair.

### Why a person cannot type it

The six bytes are almost never digits. `WiiPinTest` asserts this: for a
normal Nintendo address, **zero** of the six bytes is a keypad character.
The Android Bluetooth settings screen asks for a PIN as text, so it cannot
produce these bytes. This is the whole reason an app is needed.

---

## 2. The restrictions, one by one

### 2.1 `setPin()` and its two permissions

`BluetoothDevice.setPin(byte[])` is in the public SDK. It takes raw bytes,
which is exactly what a Wii Remote needs.

The problem is the permission. The developer documentation says the method
needs `BLUETOOTH_ADMIN`, which any app may hold. The platform source also
marks the method `BLUETOOTH_PRIVILEGED`, which the system gives only to apps
that are part of the firmware. Which check runs depends on the build.

API 37 then **deprecated** `setPin(byte[])`. The deprecation note says to use
`setPin(String)` instead, and adds that only privileged apps should set a PIN
at all. Two facts about that advice, both checked against the SDK 37
`android.jar` with `javap`:

* There is **no** `setPin(String)` in the public SDK 37. The only `setPin` an
  app can call is the deprecated `setPin(byte[])`.
* A String form would be worse here even if it existed. About half of the
  six PIN bytes are above `0x7F` on a normal address, and a String has to be
  turned back into bytes with some character set. The wrong character set
  changes those bytes, or makes the PIN the wrong length. Raw bytes cannot go
  wrong.

So the app calls the deprecated method on purpose, and says so in a comment
next to the call. It then tries a hidden `setPin(String)` through reflection
only as a last resort, and writes both results in the log.

### 2.2 The pairing-request broadcast

`BluetoothDevice.ACTION_PAIRING_REQUEST` tells an app that the stack wants a
PIN. Two limits apply:

* Android 8 and later block most implicit broadcasts to receivers that are
  declared in the manifest. The app therefore registers its receiver at run
  time. A manifest receiver would never be called.
* The broadcast is not always an ordered broadcast now, so `abortBroadcast()`
  cannot always stop the system PIN dialog. The dialog can appear for a
  moment. It closes by itself if `setPin()` worked.

### 2.3 The phone's own Bluetooth address is hidden

A SYNC-button pair needs the phone's address, because the address *is* the
PIN. An app cannot read it:

* `BluetoothAdapter.getAddress()` returns the fixed value
  `02:00:00:00:00:00` to every app since Android 6.
* `Settings.Secure` `"bluetooth_address"` needs `LOCAL_MAC_ADDRESS`, which is
  a `signature|privileged` permission.
* The files that hold the address are closed. On a Samsung phone the address
  lives in `/efs/bluetooth/bt_addr`, and `/efs` is not readable by an app.

**Work-around, no root:** the user reads the address on the phone and types
it once. On a Samsung phone:
`Settings > About phone > Status information > Bluetooth address`.
The app stores it and shows which source it used. It never invents a value.

The 1+2 mode does not need the phone address at all, so it is the easier
mode to test first.

### 2.4 There is no HID host API for apps

Android has an HID host. Its class is `BluetoothHidHost`.

* The class is marked `@SystemApi` and is not in the public SDK.
* `connect()` and `disconnect()` need `BLUETOOTH_CONNECT` **and**
  `BLUETOOTH_PRIVILEGED`.
* An app that you install from a file cannot hold `BLUETOOTH_PRIVILEGED`. It
  is `signature|privileged`: the app must be signed with the platform key or
  live in a privileged folder of the firmware.

The public profile for apps is `BluetoothHidDevice`, which makes the **phone**
behave as a keyboard or mouse. It is the opposite direction and it is no help
here.

The app still asks, through `getProfileProxy()` with profile number 4, and it
puts the exact refusal in the log. The limit is then a measured fact on your
phone, not a claim from a document.

### 2.5 The public L2CAP methods build the wrong kind of channel

A desktop program talks to a Wii Remote by opening two L2CAP channels:
PSM `0x11` for HID control and PSM `0x13` for HID interrupt. All the useful
traffic is on `0x13`.

Android 10 added two public methods, `BluetoothDevice.createL2capChannel(int)`
and `createInsecureL2capChannel(int)`. They look right, and they are not:
both build a **Bluetooth Low Energy** connection-oriented channel. The
platform fixes the socket type to the low-energy value. A Wii Remote is
Bluetooth 2.0 and has no low-energy radio, so a low-energy channel can never
reach it.

The platform once had `createL2capSocket(int)` and
`createInsecureL2capSocket(int)` on `BluetoothDevice`, which built classic
channels. Recent builds no longer carry them. The app checks for both and
reports what it finds, so you do not have to trust this sentence.

What is left is the hidden `BluetoothSocket` constructor with the socket type
set to classic L2CAP, which brings us to the next restriction.

### 2.6 What API 37 changed

API 37 (Android 17) is the newest platform at the time of writing, and it
moved three things that matter here. All three were read from the SDK 37
`android.jar`, not from a document:

1. **`setPin(byte[])` is deprecated**, as described in 2.1, with no public
   replacement.

2. **The socket type constants became public.**
   `BluetoothSocket.TYPE_L2CAP` is 3 and `BluetoothSocket.TYPE_LE` is 4, and
   both are now in the SDK. `getConnectionType()` is public too. This is
   useful: the app can now connect a socket and then **ask it** what kind of
   channel it holds, instead of guessing. The app logs that answer for every
   route it tries, so "the public method gave me a low-energy channel" stops
   being a claim and becomes a reading. The app no longer needs reflection to
   learn the value 3; only the private `mType` field still needs it.

3. **Pairing diagnostics became public.** The pairing-request broadcast now
   carries `EXTRA_PAIRING_ALGORITHM` and `EXTRA_PAIRING_CONTEXT`, and the
   bond-state broadcast carries `EXTRA_BOND_LOSS_REASON`. The app reads all
   three. `PAIRING_ALGORITHM_BREDR_LEGACY` is the value a Wii Remote should
   produce, and `BOND_LOSS_REASON_BREDR_AUTH_FAILURE` means the remote
   refused the PIN, which almost always means the pairing mode did not match
   the button that was pressed. On an older phone these extras are absent and
   the app says so rather than inventing a reason.

### 2.7 Non-SDK interface restrictions

Since Android 9 the runtime sorts every hidden member of the framework into
lists. A blocked member is not only refused: `getDeclaredMethods()` and
`getDeclaredConstructors()` **leave it out**, so reflection cannot even see
it.

One group of lists is called `max-target-o`, `max-target-p`, and so on. A
member on `max-target-o` works for an app that targets API 27 or lower, and
is blocked for an app that targets API 28 or higher.

The app uses this on purpose. It builds two flavours of the same code:

| Flavour | targetSdk | Why |
|---|---|---|
| `modern` | 36 | The normal build. Every `max-target` member is blocked. |
| `legacy` | 27 | The runtime allows `max-target-o` members, which is where the classic L2CAP socket sits on several builds. |

The two flavours have different application IDs, so both install at once and
you can compare them on one phone. The Checks screen reports how many
`BluetoothSocket` constructors reflection can see. A count of zero means the
direct route is shut on that build.

Note the limits of this trick. It widens what reflection may reach; it does
not change the Bluetooth stack. If the native socket layer refuses a
reserved PSM such as `0x13`, a lower `targetSdk` does not help. Also, an app
that targets a very old API cannot be installed at all on the newest Android
versions; API 27 is still above that bar.

### 2.8 The kernel may not understand the remote

Suppose the pair works and the system HID host connects the remote. The
remote then sends HID reports that do not follow the standard layout. A
generic HID driver makes little of them.

Linux solves this with a driver called `hid-wiimote`. Most phone kernels,
Samsung kernels included, are built without it. Then the remote pairs,
connects, and sends nothing that the system passes on.

Where the driver is present, the system gives an app the **buttons** as
normal controller key events. It does not give the accelerometer. Motion data
needs the app's own channel to the remote.

The Checks screen looks for `/sys/bus/hid/drivers/wiimote` and
`/sys/module/hid_wiimote`. `/sys` is partly closed to apps, so a negative
answer is "no sign of it", not proof.

---

### 2.9 Measured on hardware: pairing makes the direct route worse

This came from a test on a Samsung Galaxy S26+ with a genuine
`Nintendo RVL-CNT-01`, and it changes the advice above.

What worked: the app computed the six PIN bytes, `setPin(byte[])` was
accepted, and the bond state reached `BONDED`. **Automatic binary PIN pairing
works on a current Samsung phone.** The pairing request arrived as
`PAIRING_VARIANT_PIN`, as a Bluetooth 2.0 device should produce.

What happened next was not expected. Android's Bluetooth settings then showed
the remote as **"Connected"**, with a gamepad icon. The system HID host had
taken the remote by itself, because Android connects any bonded HID device
without being asked.

That is bad in two ways:

1. **Nothing useful comes of it.** The four lights on the remote keep
   blinking. They stop only when a host sends output report `0x11` to say
   which player the remote is. Android's generic HID driver does not know the
   Wii Remote's vendor report set, so it never sends anything, and no input
   device appears. The remote is "connected" and silent.

2. **It shuts the direct route.** The system HID host holds PSM `0x11` and
   PSM `0x13`. Those are exactly the two channels this app needs. While the
   system owns them, no L2CAP attempt can work, whatever the non-SDK rules
   would otherwise allow.

So on Android, **a paired Wii Remote is a problem, not a step forward**,
unless the kernel happens to have `hid-wiimote`.

The way round it is the one every desktop library already uses: do not pair
at all. A Wii Remote in 1+2 mode accepts a plain L2CAP connection with no
link key and no PIN. With no bond, Android's HID host has no reason to take
the remote, and the channels stay free. The app now offers this directly, as
"Forget, then connect directly" on the Pair screen, and it warns in the log
whenever an attempt starts while the remote is still bonded or already
connected.

This also means the SYNC-button mode, which exists to create a lasting bond,
is the wrong mode for an app that wants the raw protocol. Use 1+2.

### 2.10 Measured on hardware: the direct route is shut on Android 16

Section 2.7 said the `legacy` flavour, which targets API 27, was the one
chance at a classic L2CAP channel. A full log from a Galaxy S26+ on Android
16 (One UI build 80500) settles it. **It is not.** The route is closed, and
the reason is worth recording because it is newer than the "max-target" rules.

From the legacy build, which targets API 27:

```
Reflection can see 0 constructor(s) of BluetoothSocket.
NoSuchFieldException: No field mType in class Landroid/bluetooth/BluetoothSocket;
  (declaration of 'android.bluetooth.BluetoothSocket' appears in
   /apex/com.android.bt/javalib/framework-bluetooth.jar)
NoSuchMethodException: android.bluetooth.BluetoothDevice.createL2capSocket [int]
NoSuchMethodException: android.bluetooth.BluetoothDevice.createInsecureL2capSocket [int]
```

Read the path in that message. `BluetoothSocket` no longer lives in the
framework. It lives in the **Bluetooth APEX module**, `com.android.bt`, which
Google updates through Play. The non-SDK rules for a module like that are
absolute: hidden members are removed from reflection outright, and the
"max-target" lists, which let an app of an older target reach greylisted
members, do not apply. Targeting API 27 buys nothing at all.

Reflection sees **zero** constructors, not a reduced set. The private `mType`
field, which strategy 3 needed in order to turn a low-energy socket into a
classic one, does not exist under that name any more either.

The two public methods do run, and both fail the same way after six to ten
seconds:

```
android.bluetooth.BluetoothSocketException: A Bluetooth Socket failure occurred
  at android.bluetooth.BluetoothSocket.connect(BluetoothSocket.java:754)
```

That is the low-energy channel failing to reach a Bluetooth 2.0 device, as
section 2.5 predicted.

**Conclusion: on Android 16 an installed app cannot open the HID channels of
a Wii Remote by any route, at any target API, without root or Shizuku.** The
two build flavours are still worth keeping, because they measure this rather
than assume it, but the legacy one is no longer a hope. It is evidence.

### 2.11 Measured on hardware: this Samsung kernel HAS hid-wiimote

The same log carries a genuine surprise:

```
YES: Kernel driver hid-wiimote - /sys/bus/hid/drivers/wiimote: there;
     /sys/module/hid_wiimote: there
```

Section 2.8 said most phone kernels, Samsung kernels included, are built
without the Wii Remote driver. On this phone that is **wrong**. The driver is
registered with the HID bus.

That changes which route is worth the effort. The app cannot open the
channels itself, but it does not have to: Android's own HID host connects a
paired HID device by itself, and a kernel with this driver can then make a
real input device out of it. The buttons would arrive as ordinary controller
events, through the public input API, with no hidden member anywhere.

The app now checks whether the driver has actually **taken** the remote, not
merely whether it exists. Each device a driver has bound appears as an entry
inside `/sys/bus/hid/drivers/wiimote/`, named like `0005:057E:0306.0001`. An
empty folder means the driver is loaded and waiting.

The app also watches for input devices arriving, through
`InputManager.InputDeviceListener`, so the moment the system hands the remote
over it says so.

What this route still cannot give is motion. Android passes on the buttons a
driver reports and nothing else, so the accelerometer stays out of reach
without the direct channel.

## 3. Notes for modern Samsung phones

* One UI hides the Bluetooth address from apps in the same way as stock
  Android. Read it under
  `Settings > About phone > Status information > Bluetooth address`.
* One UI keeps a strong grip on background work. Open the app and keep it on
  screen while you pair. Turn battery limits off for the app
  (`Settings > Battery > Background usage limits`) if a long pair fails.
* Samsung phones pair a Wii Remote as a game controller in some builds. Look
  in the Checks screen for a Nintendo input device. If one is there, the
  kernel has a driver for it and the Buttons screen shows real key events.
* A Galaxy S26+ paired the remote correctly with the app's PIN, then connected
  it to the system HID host, where it sat doing nothing. See 2.9. Use the
  "Forget, then connect directly" route instead.
* A stale link key is the most common failure. The remote drops its key
  often, and then the phone and the remote disagree. Switch
  "Forget the remote first" on, which the app does by default.
* Clone remotes, and some `RVL-CNT-01-TR` units, behave differently and can
  switch off when they get an output report they do not expect. Test with a
  genuine original remote first.

---

## 4. Routes that need no root, in the order to try them

1. **Let the system pair it, then read input events.**
   Pair with the app (the app supplies the PIN), then watch the Buttons
   screen. If the kernel has `hid-wiimote`, you get real buttons through the
   standard input API. No hidden method is involved. You do not get motion.

2. **The `legacy` flavour, for the direct channel.**
   `app-legacy-debug.apk` targets API 27, so the runtime allows a wider set
   of hidden members. If the hidden `BluetoothSocket` constructor is
   reachable and the stack accepts PSM `0x13`, the app gets buttons **and**
   motion. This is the only route that gives motion without root.

3. **Shizuku, which gives shell rights without root.**
   Shizuku uses wireless debugging to run a helper with the rights of the ADB
   shell. Other projects use it to drive the system HID host, for example the
   "Wii Remote Bridge" project, which pairs remotes for Dolphin on Android 12
   and later with no root. That project reports the same limit as route 1:
   Android gives up the buttons only, because it depends on the kernel
   driver. This app detects whether Shizuku is installed and says so; it does
   not use it. Adding it is the obvious next step if routes 1 and 2 both fail
   on your phone.

4. **A hardware adapter.**
   A Mayflash DolphinBar, or a similar USB adapter, pairs the remotes itself
   and presents a plain USB HID gamepad. Through a USB-C adapter this works
   on a phone with no special permission at all, because Android supports
   USB HID gamepads. You lose the raw protocol, so you lose the accelerometer
   and the IR camera, and you must carry an extra device.

5. **Root, a custom kernel, or a platform-signed build.**
   With root you can hold `BLUETOOTH_PRIVILEGED`, drive the HID host, or load
   `hid-wiimote`. This is outside the scope of this app.

---

## 5. The short answer

| Goal | Without root |
|---|---|
| Work out the correct binary PIN | **Yes.** Pure arithmetic. The app does it and the unit tests prove it. |
| Give that PIN to the stack with no typing | **Yes, through `setPin(byte[])`**, and the call can still be refused on a build that enforces `BLUETOOTH_PRIVILEGED`. |
| Pair the remote | **Usually yes**, when the PIN is accepted and the remote is in pairing mode. |
| Read the phone's own address for a SYNC pair | **No.** The user types it once, or uses the 1+2 mode. |
| Drive the system HID host | **No.** `BLUETOOTH_PRIVILEGED` only. |
| Open the HID L2CAP channels directly | **No, measured on Android 16.** BluetoothSocket now lives in an APEX module where hidden members are removed from reflection outright, so a lower target API does not help. See 2.10. |
| Read buttons | **Yes, if** the kernel has `hid-wiimote` and the system HID host takes the remote. |
| Read the accelerometer | **Only** through the direct channel. Android never passes Wii Remote motion data to an app through the input system. |

---

## 6. State of testing

The project builds, the unit tests pass, and both APKs are signed and
installable. The protocol code follows the Linux `hid-wiimote` driver, and
the unit tests check the report layouts byte for byte.

No phone and no Wii Remote were attached to the machine that built this, so
no route above has been confirmed on real hardware here. The app is written
to report what really happens on your phone: each attempt, with the exact
exception, goes in the log and on the Checks screen. The Buttons and Motion
screens stay empty until bytes arrive from the remote. The app shows no
made-up reading and reports no connection that did not happen.

---

## 7. Sources

* [WiiBrew: Wiimote](https://wiibrew.org/wiki/Wiimote) and
  [WiiBrew: Wii Remote](https://wiibrew.org/wiki/Wii_Remote) - the protocol,
  the report numbers, and the PIN rule.
* [xwiimote PROTOCOL notes](https://sources.debian.org/src/xwiimote/2-3/doc/PROTOCOL) -
  the reverse byte order of a binary Bluetooth address.
* [BlueZ `plugins/wiimote.c`](https://sources.debian.org/src/bluez/5.23-2/plugins/wiimote.c) -
  the reference code that uses the adapter address as the PIN.
* Linux kernel `drivers/hid/hid-wiimote-core.c` - `handler_keys()` and
  `handler_accel()`, which the button and accelerometer layouts follow.
* [Android `BluetoothDevice` reference](https://developer.android.com/reference/android/bluetooth/BluetoothDevice) -
  `setPin`, `createL2capChannel`, `createInsecureL2capChannel`,
  `ACTION_PAIRING_REQUEST`.
* [Android `BluetoothHidDevice` reference](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice) -
  the only HID profile that is public, and it is the device role.
* [AOSP `BluetoothHidHost.java`](https://git.aicp-rom.com/packages_modules_Bluetooth.git/plain/framework/java/android/bluetooth/BluetoothHidHost.java) -
  `@SystemApi`, and `connect()` needs `BLUETOOTH_PRIVILEGED`.
* [Wii Remote Bridge](https://github.com/badboysm890/wii-remote-bridge) - a
  root-free Shizuku approach, and its own note that Android gives up the
  buttons only.
* [RetroAchievements forum thread](https://retroachievements.org/forums/topic/36277?comment=395429) -
  users reporting that direct pairing stopped working on recent Android.
