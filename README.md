# Manga Freedom

An open-source Android manga/manhwa reader built with Kotlin and Jetpack Compose.

## Included in the current build

- Search manga and manhwa titles through the public MangaDex catalogue.
- Browse English-translated chapter listings and open chapter pages using MangaDex's public API.
- Save and remove titles from a persistent on-device library.
- Arabic/English interface labels with an in-app language toggle.
- Dark Material 3 interface and cover thumbnails.
- English text recognition on manga pages and English-to-Arabic translation using on-device ML Kit models. The translated text is shown in an Arabic panel beneath each page; the translation model downloads on first use and can then translate offline.
- GitHub Actions builds a debug APK for testing.

## Scope and limitations

- MangaDex is the integrated catalogue/content source in this build. The project structure is intended to support additional source adapters, but third-party source plugins are not yet implemented.
- Chapter availability and page delivery depend on MangaDex and its content providers; some titles or chapters may not be available.
- The library is stored locally on the device. Reading history, offline chapter downloads, CBZ/ZIP import, and in-place replacement of original dialogue bubbles are not included yet. Page translation extracts readable English text and displays Arabic below the page; OCR may miss stylized, handwritten, or very small lettering.
- This is a debug/test APK, not a signed production release. It has not been verified on every Android device.

## Build

Open the project in Android Studio or run:

```bash
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Source and content

MangaDex is accessed through its public API. The app does not bypass DRM or access controls. Follow the source platform's terms and content policies.

## License

MIT. See [LICENSE](LICENSE).
