# GlassPlayer

Android music player project built with Kotlin, Jetpack Compose and AndroidX Media3.

## Build an installable APK with GitHub Actions

1. Create a new **public or private** repository on GitHub.
2. Upload the **contents** of this folder to the repository root (the `.github` folder must also be uploaded).
3. Open the repository's **Actions** tab.
4. Select **Build GlassPlayer APK** from the workflow list.
5. Press **Run workflow** and wait for the run to finish.
6. Open the completed run and download the **GlassPlayer-apk** artifact.
7. Extract the downloaded ZIP. The installable file is `app-debug.apk`.

You can also trigger a build automatically by pushing a commit to the `main` or `master` branch.

## Requirements

- JDK 17
- Gradle 8.9
- Android SDK Platform 34
- Android Build Tools 34.0.0

The APK produced by this workflow is a debug build for testing and personal installation. It is not a Play Store-signed release.
