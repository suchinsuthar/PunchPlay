# PunchPlay

A home screen for the Android stereo in a petrol Tata Punch. It shows the petrol left, speed, music, weather and maps on one screen, keeps a fuel log and trip list, and reads live engine data from an OBD plug.

Made for the Nippon NDROID 9PRO (1024 × 600). It should run on any landscape Android stereo from Android 8 on.

![Home screen by day](docs/home-day.png)

| Driving | At night |
|---|---|
| ![Speed dial](docs/driving-day.png) | ![Home screen at night](docs/home-night.png) |
| **Add petrol** | **Monthly report** |
| ![Add petrol](docs/add-full-day.png) | ![Monthly report](docs/report-day.png) |
| **Settings, with music always beside them** | **Good apps, one tap to install** |
| ![Settings](docs/settings-day.png) | ![Recommended apps](docs/good-apps-day.png) |
| **PunchPlay on your phone: scan and pair** | **Mileage and petrol price** |
| ![Phone page on the stereo](docs/phone-none-day.png) | ![Charts](docs/charts-day.png) |
| **Engine, live** | **Check-up** |
| ![Live engine values](docs/engine-day.png) | ![Engine check-up](docs/check-fault-day.png) |

**On the phone**

<img src="docs/p-home-day.png" width="240" alt="Phone app, petrol left"> <img src="docs/p-add-full-day.png" width="240" alt="Phone app, add petrol"> <img src="docs/p-trips-night.png" width="240" alt="Phone app, trips">

The figures in these pictures are made up.

## What it does

- **Home:** petrol gauge that goes from green to red with km left, clock, weather with air quality, map, music with mute, phone, Bluetooth, radio, videos and apps, with few and big buttons. A button for petrol pumps shows when petrol is low. Light by day and dark at night, by itself.
- **Driving:** a speed dial takes the place of the gauge. It goes from green to red at your limit and beeps above it. From 100 km/h an alarm says "Slow down". Videos, costs and settings stay locked until you stop.
- **Always beside every page:** music buttons, mute, map, phone, Bluetooth and videos. Only the pages for typing use the whole screen.
- **On your phone too:** a small app for Android phones with petrol, trips, monthly figures and papers. Phone and stereo keep the same data, straight between the two and without internet.
- **Android Auto:** a button beside Map opens [Open Headunit](https://github.com/andreknieriem/open-headunit) or an app your stereo already has, such as T-Link or ZLink. PunchPlay can install Open Headunit for you.
- **Good apps:** PipePipe, Metrolist, Auxio, AMARadio and Open Headunit with one tap, from their makers' own GitHub releases. A file is only installed if its SHA-256 and its maker's signature are right.
- **Petrol:** type any two of litres, price and total, and the third is worked out. Full tank to full tank gives the real km per litre.
- **Trips and monthly report:** distance, time, petrol and cost, with last month beside it, and charts for mileage and petrol price.
- **Papers:** PUC, insurance, service and tyre air, with a reminder dot.
- **Engine:** live values, a one-minute graph and a check-up with fault codes in plain words. It only reads. It never clears a code or changes anything in the car.
- **Backup:** every day, after each trip and after each refuel, in the folder `PunchPlay` on the stereo. The last 7 days and the first of each of 12 months are kept. A copy and tables for a spreadsheet go to a USB stick.
- **Also:** a hello with a sweeping speed dial and another line each time the car starts, a break reminder after 2 hours, and "take your phone" when you switch off.

## Install

1. Download the newest `PunchPlay` APK from [Releases](../../releases/latest) and copy it to a USB stick.
2. Open it on the stereo with its file manager. Android asks once to allow installs from there.
3. PunchPlay opens the page **Get ready**. Allow each line, choose PunchPlay as the home screen, and type your odometer.
4. For your own car picture, put a file named `car.png` with a clear background on the USB stick, then tap Settings, My car, Car photo.

### Song names

In India and some other countries Google Play Protect blocks apps from outside the Play Store that can read notifications, and Android only gives song names to such apps. PunchPlay therefore leaves them out. The music buttons work all the same. If your stereo doesn't block it, `./build.sh public songs` makes a version with song names.

### The phone app

1. On the stereo open Settings, Connections, PunchPlay Phone, and scan the code with your phone. Or download `PunchPlay-Phone.apk` from [Releases](../../releases/latest) on the phone.
2. Turn on the phone's hotspot and join it on the stereo. The same Wi-Fi for both works too.
3. Tap **Pair a phone** on the stereo and **Pair** in the phone app. Compare the six digits and tap **Same** on both.

After that they sync by themselves whenever both are on one network.

### OBD plug

Use an ELM327 plug with classic Bluetooth or Wi-Fi, not Bluetooth LE. Pair it in the stereo's Bluetooth settings (the PIN is mostly 1234 or 0000), then choose it under My Punch, Engine, Plug.

## Updates

PunchPlay looks once a day for a new version in this project's newest release and shows it under Settings, Backup and updates. You tap Update, and Android asks before it installs. A file is only used if its size and SHA-256 match the list, and if it is signed with the same key as the app you have.

## Privacy

Trips, petrol, papers and check-ups stay on the stereo, and on your phone if you pair it. What the two tell each other is encrypted and never goes over the internet. There is no account, no advertising and no tracking. The apps talk to two places on the internet: Open-Meteo for the weather, which gets your position rounded to about 1 km, and GitHub for updates and for the apps you choose to install.

## What has been tested

The rules behind the app have 73 tests, and every screen is drawn on a computer to check that all words fit. Phone and stereo have been run together on one computer, over its network. Reading a car has so far been tested only with a pretend plug. Try new versions while parked.

## Build it yourself

No Android Studio and no Gradle. You need a JDK 17 or newer and two small parts of the Android SDK:

```
sdkmanager "platforms;android-36" "build-tools;35.0.0"
./test.sh          # tests, and pictures of all screens in out/screens
./build.sh public  # out/PunchPlay-<version>.apk
./build.sh phone   # out/PunchPlay-Phone.apk
```

Your own signing key goes in `private/punchplay.p12`, with its password in `private/key-password.txt`. That folder is never uploaded. To use updates from your own account, change it in the app under Settings, Backup and updates, PunchPlay updates.

| Folder | What is in it |
|---|---|
| `app/src/main/java/app/punchplay/ui` | all screens, drawn without Android so a computer can show them too |
| `.../obd`, `fuel`, `drive`, `data` | the car, petrol, trips, storage and backups |
| `.../sync` | pairing and the encrypted talk between phone and stereo |
| `.../stereo`, `phone`, `common` | everything that needs Android |

## Thanks and licence

PunchPlay is under the [MIT licence](LICENSE). Parts come from [Car Home](https://github.com/mrtanmaypandey/car-home) 1.3.0 and [Fuel Log](https://github.com/mrtanmaypandey/fuel-log) 1.3.0 by Tanmay Pandey, both MIT at that version: see [NOTICE](NOTICE). The recommended apps are separate projects under their own licences. None of their code is in PunchPlay. The letters are based on the Saira font under the SIL Open Font Licence.

This is a private project. It has nothing to do with Tata Motors or Nippon.
