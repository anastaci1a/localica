# Catalogue

The demo app, shown on the phone as Localica Catalogue. It installs beside the old Localica and, for now, opens to a blank screen.

## Purpose

The catalogue is where the UI system will be held and judged. Its screens are described in `Catalogue.kt` with the types of [`ui_spec`](ui_spec.md). The activity does not show them yet.

It has two tabs. Controls holds every plain control. Items is one list of 50,000 rows, to feel the scrolling and to measure it.

| Contract line    | The described screens                                                                                                        |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| Job              | `catalogue` describes the whole app, and `next` answers an event                                                             |
| Given            | `catalogue` a `State`; `next` a `State` and an event                                                                         |
| Can be           | Any `State`: the chosen tab, two switches, the volume and the count of taps                                                  |
| Reports          | `next` returns the new `State`                                                                                               |
| Always true      | No screen has a problem. A pick, switch or slider that reports is described as it reported. Reset returns to the first state |
| Relies on        | [`problems`](ui_spec.md#purpose) for what a well-formed screen is                                                            |
| How it is proven | [`CatalogueTest`](../catalogue/src/test/kotlin/io/github/anastaci1a/localica/catalogue/CatalogueTest.kt)                     |
| How it is judged | By reading: the code says what is on a screen and nothing about its look                                                     |

| Contract line    | `CatalogueActivity`                                                          |
| ---------------- | ---------------------------------------------------------------------------- |
| Job              | Show an empty Compose surface, edge to edge                                  |
| Given            | The system's light or dark setting                                           |
| Can be           | Light or dark                                                                |
| Reports          | Nothing                                                                      |
| Always true      | The surface is white in light and black in dark                              |
| Relies on        | Compose and the activity library for the edge-to-edge window and the setting |
| How it is proven | Not by a test                                                                |
| How it is judged | By eye on a phone, in both settings                                          |

## Usage

Building needs JDK 17 and an Android SDK with platform 36. Run from the repository root:

```sh
./gradlew assembleRelease
```

The APK is `catalogue/build/outputs/apk/release/catalogue-release.apk`. It is minified and not debuggable.

The release build is signed with the key that the environment names. Without `LOCALICA_RELEASE_KEYSTORE` it is signed with the debug key.

| Variable                             | Holds                     |
| ------------------------------------ | ------------------------- |
| `LOCALICA_RELEASE_KEYSTORE`          | Path of the keystore file |
| `LOCALICA_RELEASE_KEYSTORE_PASSWORD` | Password of the keystore  |
| `LOCALICA_RELEASE_KEY_ALIAS`         | Alias of the key          |
| `LOCALICA_RELEASE_KEY_PASSWORD`      | Password of the key       |

CI takes the last three from secrets of the same names. It writes the keystore file from the secret `LOCALICA_RELEASE_KEYSTORE_BASE64`.

## Interface

The catalogue offers no commands and no public names to other owners. Its application id is `io.github.anastaci1a.localica.catalogue`, and it runs on Android 8 (API 26) and later.

## Dependencies

[`ui_spec`](ui_spec.md), for the types its screens are written in.

## Outputs

A release APK. CI uploads it as the artifact `localica-catalogue`.
