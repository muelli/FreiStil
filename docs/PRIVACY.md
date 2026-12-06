# Privacy

FreiStil has no INTERNET permission. It collects nothing and sends nothing over the internet.

Readings and the sensor pairing key stay on the device, in the app's private storage; the pairing key is wrapped by the Android Keystore. Uninstalling the app deletes them.

## Health Connect

Health Connect is off until you turn it on in the settings. It keeps its data on the device.

- **Write readings to Health Connect:** FreiStil writes each usable glucose reading (time and value) to Health Connect. Apps that you give access in Health Connect can read these values. Turning the switch off stops new writes; values already written stay in Health Connect until you delete them there.
- **Show other apps' glucose:** FreiStil reads the glucose that other apps wrote to Health Connect and shows it in its graph. It does not store these values.

You can remove FreiStil's access at any time in the Health Connect settings.

## Sending to other apps

Sending is off until you turn it on in the settings and tick the apps that may receive readings.

- **Send readings:** FreiStil sends each new usable glucose reading (time, value, trend and sensor start time) as an Android broadcast to the apps you ticked, on this phone only. What those apps do with the values, for example an upload, is up to them.
- Untick an app or turn the switch off to stop sending.
