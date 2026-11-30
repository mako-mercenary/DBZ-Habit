# Wii Remote Probe

An Android app in Kotlin that connects an original Nintendo Wii Remote
(`RVL-CNT-01`) over Bluetooth Classic. It works out the correct binary PIN by
itself, gives that PIN to the Bluetooth stack with no typing, and then tries
every route to the remote's data.

The app reports only what really happens. It shows no button state and no
motion reading that did not arrive from the remote, and it reports no
connection that did not open. Where Android refuses a step, the app shows the
exact refusal.

**Read [docs/ANDROID_BLUETOOTH_RESTRICTIONS.md](docs/ANDROID_BLUETOOTH_RESTRICTIONS.md)
before you expect motion data.** Some of what a Wii Remote needs is closed to
an app that you install from a file. That document says which parts, and why.

---

## What it does

| Function | Where |
|---|---|
| Asks for the Bluetooth permissions of Android 12 and later | Devices screen |
| Scans for classic Bluetooth devices and marks the Wii Remotes | Devices screen |
| Works out the six PIN bytes for both pairing modes | Pair screen |
| Pairs with no typing, through `setPin(byte[])` | Pair screen |
| Forgets a stale link key first | Pair screen |
| Opens the HID channels, by seven different routes | Pair screen, Checks screen |
| Shows live button state | Buttons screen |
| Shows live accelerometer readings in raw counts and in g | Motion screen |
| Sets the player lights and the motor | Buttons screen |
| Reads the battery level and the accelerometer calibration | Buttons, Motion |
| Lists what this phone and this Android build allow | Checks screen |
| Keeps a full log, and saves or sends it | Log screen |

## The PIN rule

The PIN of a Wii Remote is six raw bytes: a Bluetooth address in reverse byte
order. Which address depends on the button you press.

| You press | The PIN is |
|---|---|
| The red SYNC button under the battery cover | the **phone's** address, reversed |
| Buttons 1 and 2 together | the **remote's** address, reversed |

Example: a phone with the address `11:22:33:44:55:66` gives the SYNC-button
PIN `66 55 44 33 22 11`.

Almost none of these six bytes is a keypad character, so the Android
Bluetooth settings screen cannot pair a Wii Remote. Only an app that calls
`setPin(byte[])` can. API 37 deprecated that method and names
`setPin(String)` as the replacement, but no `setPin(String)` exists in the
public SDK, so the deprecated call is still the only public route. The app
uses it on purpose.

The SYNC-button mode needs the phone's own address, and Android hides that
value from apps. Type it once in the Pair screen. On a Samsung phone, read it
under `Settings > About phone > Status information > Bluetooth address`.

**Start with the 1+2 mode.** It needs no typed address, because the PIN comes
from the remote's own address, which the scan already gave the app.

---

## Build

The project is a complete, standalone Android Studio project. Open the
`wii-remote-android` folder in Android Studio, or build from a terminal:

```bash
cd wii-remote-android
./gradlew assembleModernDebug assembleLegacyDebug
./gradlew testModernDebugUnitTest      # the PIN and protocol tests
```

The APKs land here:

```
app/build/outputs/apk/modern/debug/app-modern-debug.apk
app/build/outputs/apk/legacy/debug/app-legacy-debug.apk
```

Both are signed with the debug key in `app/debug.keystore`, so they install
on any phone with "install unknown apps" on.

Requirements: JDK 17 or later, Android SDK platform 37, build tools 37.0.0.
Set `sdk.dir` in `local.properties` if Android Studio has not already.

### The two flavours

Both flavours hold the same code. They differ in `targetSdkVersion`, and that
one value decides how much of the hidden Bluetooth interface the Android
runtime lets the app reach through reflection.

| APK | targetSdk | Use it for |
|---|---|---|
| `app-modern-debug.apk` | 36 | Normal use. Pairing, buttons through the system input path. |
| `app-legacy-debug.apk` | 27 | The direct L2CAP route, which is the only route that gives motion data without root. |

The flavours have different application IDs, so install both and compare
them. The Checks screen reports how many hidden `BluetoothSocket`
constructors each one can see.

---

## How to use it

1. Install an APK and open the app.
2. On the **Devices** screen, grant the permissions and turn Bluetooth on.
3. Put fresh batteries in the remote. A weak battery is the most common cause
   of a pair that starts and then stops.
4. Put the remote in pairing mode:
   - press **1 and 2 together** (easier: no typed address needed), or
   - open the battery cover and press the small red **SYNC** button.
   The four lights blink. You have about 20 seconds.
5. Tap **Scan**. A Wii Remote shows in green with the reason it was marked.
6. Tap the remote in the list.
7. Go to the **Pair** screen. Set the mode to the button you pressed. The app
   shows the six PIN bytes it will use.
8. Tap **Pair, then connect**.
9. Watch the **Log** screen. Every step is there: the bond state, the pairing
   variant the stack asked for, the result of each `setPin()` call, and each
   channel attempt with its exact exception.
10. If the link opens, the **Buttons** and **Motion** screens fill with live
    data. If it does not, the **Checks** screen says which door was shut.

If the lights stop blinking, press the buttons again and scan again. A Wii
Remote answers nothing once it leaves pairing mode.

### Start here, if you want the motion data

Do **not** pair first. Measured on a Galaxy S26+: pairing works, and then
Android connects the remote to its own HID host, which holds the two channels
this app needs and does nothing useful with them. The remote's lights keep
blinking and no data arrives.

Instead: choose the remote, press 1 and 2 so the lights blink, and use
**"Forget, then connect directly"** on the Pair screen. A Wii Remote in 1+2
mode accepts a channel with no pairing and no PIN, and an unpaired remote is
one Android will not take for itself.

Use the pairing buttons when you want to test the PIN arithmetic itself, or
when you want the system HID host to try the remote on a phone whose kernel
has the `hid-wiimote` driver.

### Motion and pointing are two different things

A common mix-up, worth stating plainly:

| What you want | Where it comes from | Needs a sensor bar? |
|---|---|---|
| Tilt, shake, swing (**motion**) | the accelerometer inside the remote | **No** |
| Aiming a cursor at a screen (**pointing**) | the infrared camera in the nose of the remote | Yes |

The sensor bar is not a sensor. It is two groups of infrared lights. The
camera inside the remote looks at them and works out where the remote is
aimed. Famously, two candles do the same job.

This app reads the accelerometer, so the Motion screen works with no bar
anywhere near it. It does not read the camera, so it cannot do pointing.

### What to expect

* **The pair itself** usually works. The app supplies the PIN that no keypad
  can type.
* **Buttons** arrive if the phone's kernel has the `hid-wiimote` driver and
  the system HID host takes the remote. Most phone kernels leave that driver
  out.
* **Motion** needs the app's own channel to the remote. Android's public
  L2CAP methods build a Low Energy channel, and a Wii Remote has no Low
  Energy radio, so this route depends on reaching a hidden classic socket.
  Try the `legacy` APK. The Checks screen will tell you whether the runtime
  allows it on your phone.

---

## Project layout

```
wii-remote-android/
  app/src/main/java/com/wiiprobe/
    MainActivity.kt            one screen; also catches real controller events
    WiiProbeViewModel.kt       all the state the screens read
    bt/
      WiiPin.kt                the PIN arithmetic. Pure, and unit tested.
      HostAddress.kt           five ways to find the phone's own address
      WiiScanner.kt            classic discovery, and Wii Remote recognition
      PairingAutomator.kt      the pairing-request receiver and setPin()
      L2capTransport.kt        seven ways to open the HID channels
      WiiRemoteSession.kt      the report loop, lights, motor, calibration
      CapabilityProbe.kt       what this phone and this build allow
    protocol/
      WiiProtocol.kt           report numbers, button bits, byte layouts
      AccelCalibration.kt      the EEPROM block at 0x16, and counts to g
    input/HidInputMonitor.kt   the system input path: real key events only
    log/                       the log store and its export
    ui/                        the Compose screens
  app/src/modern/              manifest for targetSdk 36
  app/src/legacy/              manifest for targetSdk 27
  app/src/test/                unit tests for the PIN and the protocol
  docs/ANDROID_BLUETOOTH_RESTRICTIONS.md
```

The protocol code follows the Linux kernel driver `hid-wiimote`
(`handler_keys()` and `handler_accel()`). The unit tests check the button
bits and the accelerometer packing byte for byte, so a mistake there fails
the build rather than showing a wrong reading on the phone.

---

## State of testing

The project builds, the unit tests pass, and both APKs are signed. No phone
and no Wii Remote were attached to the machine that built it, so no route has
been confirmed against real hardware here. The app is built to measure and
report, so the Log and Checks screens are the record of what your phone does.
