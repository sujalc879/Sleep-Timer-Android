# Run Sleep timer on your phone

Connect your unlocked phone using a USB data cable. Keep USB debugging enabled and accept any **Allow USB debugging** prompt.

## Normal use: build, install and open

Run these commands in your Mac's Terminal:

```sh
cd ~/coding/projects/Sleep-Timer-Android
bash ./scripts/run-phone.sh
```

The script selects the existing SDK and JDK, builds the debug APK, installs it and opens the app.

## Only if the phone is not detected

Restart ADB from your Mac's Terminal:

```sh
export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"
adb kill-server
adb start-server
adb devices -l
```

- If the phone shows `unauthorized`, unlock it and accept the debugging prompt.
- If the list is empty, reconnect directly to the Mac, bypassing any USB hub. Try another USB data cable if needed.
- Once the phone appears with status `device`, run the normal-use commands above again.

You do not need to restart ADB every time.

## Reopen the installed app

Tap **Sleep timer** in your phone's app drawer. Rebuilding is only needed when you want to install your latest code changes.

## Wireless debugging: commands used in this session

The Mac and phone were on the same Wi-Fi network. On the phone, enable Developer options > Wireless debugging. To pair, open "Pair device with pairing code". In the Mac's Terminal, use the IP and pairing port shown in that dialog (the pairing port is not necessarily the connection port):

```sh
cd ~/coding/projects/Sleep-Timer-Android
ADB="$HOME/Library/Android/sdk/platform-tools/adb"
"$ADB" pair <pairing-IP>:<pairing-port>
```

Replace the placeholders and enter the phone's pairing code when prompted. The pairing port can change when the dialog is reopened. Check the connection:

```sh
"$ADB" devices -l
```

The phone should appear with status `device`. If it is paired but not connected, use the IP and connection port shown on the Wireless debugging screen:

```sh
"$ADB" connect <wireless-IP>:<connection-port>
```

From the project root, build the debug APK with JDK 21, install it, and start its main activity:

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) ./gradlew :app:assembleDebug
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" shell am start -n com.sujal.sleeptimer.debug/com.sujal.sleeptimer.MainActivity
```

`-r` updates an existing installation signed with the same key. In this session that update failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` because the existing debug copy had a different signature.

After accepting the loss of the debug copy's local app data, the old copy's Device Admin privilege was deactivated on the phone in Settings > Device admin apps. The following commands then removed the old debug copy and installed the new APK:

```sh
"$ADB" uninstall com.sujal.sleeptimer.debug
"$ADB" install app/build/outputs/apk/debug/app-debug.apk
```

Uninstalling deletes that copy's local data. It is not needed for a normal update signed with the same key. The benchmark copy was not removed.

Finally, the `am start` command above launched the debug copy. This read-only check showed its MainActivity as resumed:

```sh
"$ADB" shell dumpsys activity activities | grep -i resumed
```

## Pairing troubleshooting

Earlier pairing attempts returned a protocol fault. A fresh pairing-code attempt succeeded after the ADB server was restarted; the exact cause was not established. Restarting the server disconnects active ADB connections:

```sh
"$ADB" kill-server
"$ADB" start-server
```

Then reopen the pairing-code dialog and use its new IP, port and code. A server restart is not needed every time.
