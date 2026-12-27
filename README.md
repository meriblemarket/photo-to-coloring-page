# Photo to Coloring Page

Android app that turns photos into outlines for coloring books. Everything runs on the phone; the app has no internet permission.

## Get an installable APK

**GitHub:** put these files (including the `.github` folder) at the top of a repository. The "Build APK" action runs on each push. Open the finished run, download `coloring-page-app`, unzip it, and open the APK on your phone.

**Android Studio:** open this folder, let it sync, then press Run.

The APK is a debug build for testing. Google Play needs a signed release bundle.

## Where things are

- `app/src/main/assets/index.html`: the screens, outline drawing and PDF export
- `app/src/main/java/com/merible/coloring/MainActivity.java`: camera, photo picker and saving
- `app/src/main/res/values/strings.xml`: the app name
- `app/build.gradle`: the app ID (`com.merible.coloring`), which can't change after publishing on Google Play
