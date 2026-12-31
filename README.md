<p align="center">
  <img src="docs/images/readme-icon.png" width="96" alt="AudioRecords icon">
</p>

<h1 align="center">AudioRecords</h1>

<p align="center">A light, private Android app to find, filter, share and delete the audio files on your phone, such as call and voice recordings.</p>

## Why this app exists

In 2020, Samsung phones saved every call recording as a file, but there was no good way to work
with them. The Phone app and the built-in file manager couldn't search recordings by contact or
date, show their total size, or share or delete many at once, so clearing out months of
recordings meant going through them one by one.

AudioRecords started as a Samsung-only Call Records app to fix exactly that. It is now a general,
lightweight audio app with the same aim: make your recordings easy to find, share and clean up.

## Features

- **Your folders, your file names.** Choose the folders your audio is in, and for each one the
  file patterns to show, such as `Call Recording {name}_{date:yyMMdd}_{time:HHmmss}`. The title
  is built from parts of the file name, and the date and time come from the name or from the file.
  Only audio that fits is listed.
- **Search and filter** by text, date range and time of day, and sort by date, name, size or
  length, with a fast scroller for long lists.
- **Sizes at a glance:** each audio shows its length and size, and a selection shows its total.
- **Share or delete** any number of audios at once, through Android's own share sheet and delete
  confirmation.
- **Backup and restore** of your folders and file patterns, including automatic backups to a
  folder you choose.
- **Private:** no internet access, no accounts, no tracking. Your audio never leaves the phone.

Android 10 or later.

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
