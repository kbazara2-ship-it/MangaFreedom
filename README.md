# Manga Freedom

Open-source Android manga reader project. The current development build provides a MangaDex title search and a local in-app library.

## Current implementation (0.1.0)

- Native Android app built with Kotlin and Jetpack Compose.
- MangaDex title search over the public MangaDex API.
- Cover thumbnails, title, status and English description.
- Add/remove titles in the in-memory library while the app process is running.
- Dark Material 3 interface.
- GitHub Actions workflow builds a debug APK and publishes it as a workflow artifact.

## Not implemented yet

Chapter browsing and reading, persistent library storage, reading history, downloads/offline reading, CBZ/ZIP import, bilingual Arabic/English UI, and third-party source plugins are not included in this initial build. They remain planned work; this repository does not claim them as completed features.

## Build

Open the project in Android Studio or run:

```bash
gradle assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Source

MangaDex is the first integrated catalogue source. The app does not bypass DRM or access controls.

## License

MIT. See [LICENSE](LICENSE).
