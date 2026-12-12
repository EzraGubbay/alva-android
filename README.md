# Alva for Android

A small Markdown viewer and editor for Android, with typeset math. The phone companion of
[Alva](https://github.com/EzraGubbay/alva) for macOS, with the same look.

Native: Kotlin, Jetpack Compose and Material 3. No web view, no network access, no account.

## What it does

- **Reading view.** Headings, lists, task lists, tables, quotes, callouts (`> [!note]`), code with syntax colours,
  front matter, `==highlights==`, `[[wiki links]]` and bold term labels such as `**Theorem:**`.
- **Math.** `$…$` and `\(…\)` in a line, `$$…$$` and `\[…\]` on their own, typeset on the device.
- **Edit view.** The Markdown source with headings, emphasis, code and formulas styled as you type, a row of
  formatting buttons above the keyboard, lists that continue on Enter, undo and redo.
- **Files.** Opens `.md` files from any app or the file picker, keeps a list of recent files, reopens the last one,
  and saves your changes when you leave the app.
- Light and dark themes, adjustable text size, right-to-left text.

## Install

With [Obtainium](https://github.com/ImranR98/Obtainium): add an app with the source URL

```
https://github.com/EzraGubbay/alva-android
```

Or download the APK from the [latest release](https://github.com/EzraGubbay/alva-android/releases/latest).
Android 8.0 or later.

## Limits

- Formulas are typeset by JLaTeXMath, which knows less TeX than MathJax on the desktop. A formula it cannot read is
  shown as its source.
- Mermaid diagrams and raw HTML are shown as source. Images are shown as a caption.
- One file is open at a time.

## Build

Needs JDK 17 and the Android SDK (platform 36).

```
./gradlew testDebugUnitTest assembleDebug
```

## Release

`version.properties` holds the version. To release: raise `VERSION_NAME` and `VERSION_CODE` on `main`, then push the
tag `v<VERSION_NAME>`. The release workflow builds the signed APK and publishes it.

Signing reads four values from the environment, or from an untracked `keystore.properties` at the repository root:
`ALVA_KEYSTORE_FILE`, `ALVA_KEYSTORE_PASSWORD`, `ALVA_KEY_ALIAS`, `ALVA_KEY_PASSWORD`. In GitHub Actions the keystore
itself is the secret `ALVA_KEYSTORE_BASE64`. Without them a release build is left unsigned.

## Licences

Alva is under the MIT licence (`LICENSE`). The bundled fonts, Source Serif 4, Source Sans 3 and IBM Plex Mono, are
under the SIL Open Font License (`licenses/FONTS-OFL.txt`).
