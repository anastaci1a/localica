---
hull_files:
  - app/src/main/AndroidManifest.xml
  - app/build.gradle.kts
  - docs/product.md
hull_hash: 6615406a2f7b916db51b98e1fbcb5b89ed4badc3dc639de3127d376b0313006a
---
# Localica

An Android player for music stored on your device. Browse folders, albums and artists, organize playlists, and keep separate listening queues.

Saved queues, configurable navigation, bulk tag/artwork editing, local synced lyrics, and background playback. Core features work offline without an account. Optional Last.fm sync reads listening statistics by username. Liquid Glass floating controls complement a frosted Queue drawer.

Requires **Android 8+**. Supports MP3 and AAC/M4A, plus WAV, FLAC, Ogg, and Opus where the device provides a decoder. Songs advance through the active queue.

[Download development APKs](https://github.com/anastaci1a/localica/releases) · [Build and test](docs/development/build.md) · [Project plan](docs/README.md) · [Report an issue](https://github.com/anastaci1a/localica/issues)

[Documentation](docs/README.md) · [Interface contract](docs/interface/materials-and-controls.md) · [Contributing](agents/README.md)

`build_only` and single-API `focused_api` [prototype runs](docs/development/prototypes.md) can be green but incomplete; read the delivery decision rather than the run color.
The signed APK pair is build output, not device evidence.

<table>
  <tr>
    <td align="center"><img src="docs/assets/screenshots/library.png" width="170" alt="Library in the five-per-row gallery with album and artist covers, floating navigation and the mini-player"><br><sub>Library</sub></td>
    <td align="center"><img src="docs/assets/screenshots/album.png" width="170" alt="To Pimp a Butterfly album page with artwork fading into its track list"><br><sub>Album</sub></td>
    <td align="center"><img src="docs/assets/screenshots/artist.png" width="170" alt="Alfa Mist artist page with Play and Shuffle controls and an album row"><br><sub>Artist</sub></td>
    <td align="center"><img src="docs/assets/screenshots/player.png" width="170" alt="Full-screen player showing Ugetsu artwork, playback controls and the Queue handle"><br><sub>Player</sub></td>
    <td align="center"><img src="docs/assets/screenshots/queue.png" width="170" alt="Frosted Queue drawer with ten songs and Kid A playing"><br><sub>Queue</sub></td>
  </tr>
</table>

<p align="center"><img src="docs/assets/screenshots/lyrics.gif" width="300" alt="Opening the player from the Library, showing synced lyrics, tapping a line to seek, and returning to the Library"></p>

Previews captured in v0.30.3 using silent demo files. Album artwork and track names come from albums by Radiohead, Kendrick Lamar, Alfa Mist, Art Blakey & The Jazz Messengers and Joey Bada$$. The lyrics are from Joey Bada$$’s “Righteous Minds”. Artwork and lyrics belong to their respective rights holders and are not included in the app.
