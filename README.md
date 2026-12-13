# TetherNcm

TetherNcm adds a **USB tethering protocol** menu to the Personal hotspot page in Xiaomi HyperOS Settings. Use the built-in MIUIX dropdown to switch between **RNDIS** and **NCM**.

![USB tethering protocol menu with NCM selected](docs/images/protocol.png)

Turn off USB tethering before changing protocols. The menu is disabled while tethering is active.

![Disabled protocol menu with a reminder to turn off tethering](docs/images/locked.png)

## Compatibility

- Tested on a Xiaomi 17 Pro Max (`popsicle`) running Android 17. Tests covered switching protocols, starting and stopping NCM tethering, and local connectivity between the phone and a Mac.
- Requires LSPosed with libxposed API 102 support. The APK requires Android 15 or later. Other devices and OS versions are untested.
- The module relies on Xiaomi's hotspot settings and MIUIX controls. Both the phone's USB implementation and the computer's drivers must support the selected protocol.

## Setup

1. Install the APK and enable **TetherNcm** in LSPosed. Select only **Settings** (`com.android.settings`) as the scope.
2. Force stop Settings, reopen it, and go to **Personal hotspot**.
3. Connect your computer with a USB data cable. With USB tethering off, open **USB tethering protocol** and select **RNDIS** or **NCM**.
4. Turn on USB tethering and wait for the phone to report that it is sharing the connection. If the computer does not detect a network adapter, turn off tethering and try the other protocol.

The selection updates the global Android setting `tether_force_usb_functions`. A value of `0` selects RNDIS and `1` selects NCM. On the tested device, changes took effect without a reboot.

**Disabling or uninstalling the module leaves the selected protocol in place.** To restore the system default, turn off USB tethering and remove the override using ADB.

```sh
adb shell settings delete global tether_force_usb_functions
```

## Troubleshooting

NCM can take a few seconds to start. TetherNcm blocks duplicate start requests while waiting and helps Settings recognize interfaces such as `ncm0`. After 10 seconds, it refreshes the page. The system may still be processing the request.

To check the saved setting, the protocol selected by the tethering service, and the phone's network interfaces, run these commands in order.

```sh
adb shell settings get global tether_force_usb_functions
adb shell dumpsys tethering | grep -m1 mUsbTetheringFunction
adb shell ip -br addr
```

On the tested device, a successful NCM connection showed `mUsbTetheringFunction: NCM` and an IP address on `ncm0`. If the menu is missing, check the module scope and search the LSPosed logs for `TetherNcm` and `Cannot install Settings hooks`.

## Build

Use JDK 25 and Android SDK 37. The application ID is `io.github.wxxsfxyzm.tetherncm`.

```sh
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

For a signed release, copy [keystore.properties.example](keystore.properties.example) to `keystore.properties` in the project root and enter your own keystore path, alias, and passwords. Relative paths in `storeFile` resolve from the project root. Keep the keystore and credentials out of version control.

```sh
./gradlew :app:assembleRelease
```

Release builds use R8 and resource shrinking. The signed APK is written to `app/build/outputs/apk/release/app-release.apk`. If the installed APK uses a different signing key, uninstall it first, install the new APK, and re-enable the module in LSPosed.

## License

The source code is licensed under the [Apache License 2.0](LICENSE).
