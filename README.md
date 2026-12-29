# மளிகை பில்: trial Android app

Tamil voice billing for one shop. Bills and prices stay on the phone (`shop.json` in the app's private storage).
Uninstalling the app can delete them.

## Get the APK
1. Put these files in a GitHub repository, keeping the `.github` folder.
2. Open **Actions** and wait for **Build APK** to finish.
3. Open **Releases** and download `kadai-bill.apk` on the phone.

Or open the folder in Android Studio and press Run.

`app/trial.keystore` is a test key only (password `android`). Make a private key before any Play Store release.

- `app/src/main/assets/index.html`: screens, price list, item matching
- `app/src/main/java/in/kadai/bill/MainActivity.java`: speech, storage, sharing
