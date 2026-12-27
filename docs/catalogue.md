# Catalogue

The demo app, shown on the phone as Localica Catalogue. It installs beside the old Localica and, for now, opens to a blank screen.

## Purpose

The catalogue is where the UI system will be held and judged. It has no UI system, controls, theme or screens yet.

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

None.

## Outputs

A release APK. CI uploads it as the artifact `localica-catalogue`.
