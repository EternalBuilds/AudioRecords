<p align="center">
  <img src="docs/images/readme-icon.png" width="96" alt="AudioRecords icon">
</p>

<h1 align="center">AudioRecords</h1>

<p align="center">A light, private Android app to find, filter, share and delete the audio files on your phone, such as call and voice recordings.</p>

<p align="center">
  <a href="https://github.com/EternalBuilds/AudioRecords/releases/latest"><img src="https://img.shields.io/github/v/release/EternalBuilds/AudioRecords?style=for-the-badge&logo=github&label=release" alt="Latest release" /></a>
  <img src="https://img.shields.io/badge/Android-10%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 10+" />
  <a href="LICENSE"><img src="https://img.shields.io/github/license/EternalBuilds/AudioRecords?style=for-the-badge" alt="License: Apache 2.0" /></a>
</p>

## Why this app exists

In 2020, Samsung phones saved every call recording as a file, but there was no good way to work
with them. The Phone app and the built-in file manager couldn't search recordings by contact or
date, show their total size, or share or delete many at once, so clearing out months of
recordings meant going through them one by one.

AudioRecords started as a Samsung-only Call Records app to fix exactly that. It is now a general,
lightweight audio app with the same aim: make your recordings easy to find, share and clean up.

## What’s new in 1.1.1

1.1.1 makes small fixes to 1.1.0, which brought:

- **Richer file patterns:** optional text in `[ ]`, choices with `|`, `{*}` for any text, and
  dates with month and day names, such as `31 Dec 2026`.
- **Date and time chips** with many more formats, each showing an example.
- **Files no pattern fits** are listed on the folder and pattern pages.
- **A much faster scroller** in long lists, and filters that stay in place while selecting.
- **Backups** now include the automatic backup settings.

## Features

- **Your folders, your file names.** Choose the folders your audio is in, and for each one the
  file patterns to show, such as `Call Recording {name}_{date:yyMMdd}_{time:HHmmss}`. The title
  is built from parts of the file name, and the date and time come from the name or from the file.
  Parts can be optional, as in `Call [recording ]{name}`, or skipped with `{*}`, and dates may
  use month and day names, as in `{date:dd MMM yyyy}` for `31 Dec 2026`. The date and time chips
  show each format with an example. Only audio that fits is listed, and the editor lists the
  files no pattern fits.
- **Search and filter** by text, date range and time of day, and sort by date, name, size or
  length, with a fast scroller for long lists.
- **Sizes at a glance:** each audio shows its length and size, and a selection shows its total.
- **Share or delete** any number of audios at once, through Android's own share sheet and delete
  confirmation.
- **Backup and restore** of your folders, file patterns and automatic backup settings, with
  automatic daily, weekly or monthly backups to a folder you choose.
- **Private:** no internet access, no accounts, no tracking. Your audio never leaves the phone.

Android 10 or later.

<p align="center">
  <img src="metadata/en-US/images/phoneScreenshots/1_home_light.png" width="18%" alt="The list of recordings, grouped by day">
  <img src="metadata/en-US/images/phoneScreenshots/2_select_share_delete.png" width="18%" alt="Three recordings selected, with their total size, Share and Delete">
  <img src="metadata/en-US/images/phoneScreenshots/3_filter_by_date.png" width="18%" alt="Recordings filtered by a date range">
  <img src="metadata/en-US/images/phoneScreenshots/4_folders.png" width="18%" alt="The folders shown">
  <img src="metadata/en-US/images/phoneScreenshots/5_file_pattern.png" width="18%" alt="Editing a file pattern">
  <br />
  <img src="metadata/en-US/images/phoneScreenshots/6_date_formats.png" width="18%" alt="Date formats, each with an example">
  <img src="metadata/en-US/images/phoneScreenshots/7_file_pattern_preview.png" width="18%" alt="A file pattern with its preview">
  <img src="metadata/en-US/images/phoneScreenshots/8_backup.png" width="18%" alt="Backup and restore">
  <img src="metadata/en-US/images/phoneScreenshots/9_home_dark.png" width="18%" alt="The list in dark mode">
</p>
<!-- Keep this list the same as metadata/en-US/images/phoneScreenshots, which F-Droid shows. -->


## Download

<p align="center">
  <a href="https://eternalbuilds.github.io/fdroid/repo/"><img src="https://f-droid.org/badge/get-it-on.png" alt="Get it on F-Droid" height="80" align="center" /></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/EternalBuilds/AudioRecords"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="80" align="center" /></a>
</p>

### F-Droid

AudioRecords is in the EternalBuilds F-Droid repository, so updates arrive as soon as they're released. In F-Droid, Droid-ify or Neo Store, open **Repositories**, tap **+**, and scan the QR code or paste the link.

<table align="center">
  <tr>
    <td align="center"><img src="docs/images/fdroid-repo-qr.png" alt="QR code for the EternalBuilds F-Droid repository" width="180" /></td>
    <td>
      <strong>Repository</strong><br />
      <a href="https://eternalbuilds.github.io/fdroid/repo?fingerprint=40266435d93dcc5a08178034f78dc7554aebb77d9beddb9a6391e3ac6c272e9c"><code>https://eternalbuilds.github.io/fdroid/repo</code></a><br /><br />
      <strong>Fingerprint (SHA-256)</strong><br />
      <code>40266435D93DCC5A08178034F78DC7554AEBB77D9BEDDB9A6391E3AC6C272E9C</code>
    </td>
  </tr>
</table>

On your phone, opening the repository link adds it directly.

### Obtainium or GitHub

[Obtainium](https://github.com/ImranR98/Obtainium) installs and updates AudioRecords straight from the GitHub releases. You can also download the APK from the [latest release](https://github.com/EternalBuilds/AudioRecords/releases/latest) yourself.

## Verify a download

Official AudioRecords APKs are signed with this certificate (SHA-256):

```
42:6C:43:60:52:E0:F7:16:84:83:DE:7E:D9:C6:3B:0E:2B:B9:A8:7C:2F:5A:08:97:47:02:FA:69:4E:0B:62:96
```

Check an APK with `apksigner verify --print-certs AudioRecords-*.apk`, and a download with `shasum -a 256 -c SHA256SUMS` from the release. An APK signed with any other certificate is not from this project.

`SHA256SUMS` and the release tags are also signed with the EternalBuilds release PGP key, named "SMS2Email+ Releases" ([public key](docs/release-key.asc)):

```
F1EA 6CC5 2D14 37B8 CBF1  CA66 104F 74A7 97BB 8C84
```

```bash
gpg --import docs/release-key.asc
gpg --verify SHA256SUMS.asc SHA256SUMS
```

## Build it yourself

```sh
git clone --recurse-submodules https://github.com/EternalBuilds/AudioRecords
cd AudioRecords
./gradlew assembleDebug
```

The `kit` folder is a git submodule with code shared by the EternalBuilds apps:
[EternalBuilds/Android-Kit](https://github.com/EternalBuilds/Android-Kit).

## License

Apache License 2.0. See [LICENSE](LICENSE).
