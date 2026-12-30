# Font Picker

<img src="package/favicon.png" width="96" align="right" alt="">

Change the font of the whole head unit. Font Picker is a [NEMESIS](https://github.com/xwtk/hmg_nemesis) package for Hyundai, Kia and Genesis cars with a Gen5W head unit (Android 4.4). It lists about 2,000 fonts from Google Fonts, takes your own from a USB drive, shows how each one looks, and sets the one you pick from the next restart.

Font Picker is free. If it is useful to you, you can support the work on it; sponsoring is entirely optional.

[![Sponsor via GitHub](https://img.shields.io/badge/Sponsor%20via%20GitHub-FAFAFA?style=for-the-badge&logo=githubsponsors&logoColor=black)](https://github.com/sponsors/alexkozler)

**Checked against 20 firmware versions** of Hyundai, Ioniq, Kia and Genesis, from 231215 to 261103: North America, Korea, the Middle East, India and Brazil. [The full list](#where-it-works) says what that covers.

![Browsing Google Fonts](docs/browse.png)

![The fonts on the head unit, with the one in use](docs/my-fonts.png)

![Fonts on a USB drive](docs/usb.png)

The chosen font in another app, NEMESIS Manager:

![NEMESIS Manager in Permanent Marker](docs/manager.png)

## Install

1. Download the [latest release](https://github.com/alexkozler/Gen5W-FontPicker/releases/latest): `font-picker-….zip` to install with NEMESIS, or `Font-Picker-…-USB.zip` to unpack onto an empty USB drive for NEMESIS Manager. NEMESIS has to be 1.18.0 or newer.
2. Open **Font Picker** in NEMESIS Manager, pick a font, press **Download**, then **Apply Font**.
3. Restart the head unit when it asks. Do this parked: sound, navigation and the camera are off until it is back.

The head unit needs an internet connection to browse and download. A font that is downloaded or in use needs none.

**Your own fonts:** put `.ttf` files on the root of a USB drive, not in a folder, and open the **USB** page. **Apply Font** copies the font to the head unit, so the drive is not needed after that. The names of the files do not matter: Font Picker goes by the name in the font, and shows the regular and bold files of a family as one font.

**To go back:** My Fonts > Factory Font > Apply Font, and restart. Deleting the font in use, or uninstalling the package, brings the factory font back as well.

## Good to know

- It keeps up to five fonts, because font files take up room and these head units do not have much storage. Delete one to add another.
- Browsing writes no fonts to the storage: previews stay in memory, and only the ones near what is on the screen. The list of fonts is saved once a week.
- Fonts from a USB drive have to be TrueType (`.ttf`), as the factory's are, and no larger than 16 MB. Of a variable font, which has all its weights in one file, Android 4.4 only shows the default one.
- Every font is fitted to the factory font's line height, and a wide one is made a little smaller. If text is still wider than the factory's, the app says by how much, as some may be cut off.
- Letters with long tails, as many handwriting fonts have, are moved up a little so that apps do not cut the tails off, and made smaller if that is not enough. For the few fonts where some would still be cut off, the app says so.
- Letters a font does not have, such as Korean ones, come from the head unit's own fonts.
- CarPlay, Android Auto and the N pages of N cars keep their fonts. The navigation map and the voice assistant may keep theirs as well: that has not been looked at yet.

## Where it works

| | Software the package was checked against |
| --- | --- |
| Hyundai | North America 260206, 260507, 260903 · Korea 260902, 261103 · Middle East 251202 · India 260430 · Brazil 260415 |
| Ioniq | North America 231215, 250818 |
| Kia | North America 260206, 260507, 260903 · Korea 260902 · Middle East 251202 |
| Genesis | North America 260206, 260507, 260903 · Korea 260902 · Middle East 260326 |

Those are 20 versions. Checked means that the package's changes to the factory apps fit that software, tried on a PC.

**Used in a car:** version 0.1.0, in a 2022 Hyundai Ioniq 5 with software 260903. What is new since then, such as the USB page, has only been tried on an Android 4.4 emulator so far. No Kia or Genesis has had it yet: Kia's home screen was tried on the emulator too.

On other software NEMESIS checks this itself during the install. If a change does not fit, it does not install the package and the head unit stays as it is. That is the case with Ioniq, North America 230616, the one version of the 21 looked at that does not fit.

## How it works

No factory file is overwritten. NEMESIS LivePatch puts changed copies over them at each start:

- the head unit's regular and bold font files become the chosen font, and the font list leads every plain font name to them;
- Bluetooth settings, and on a Kia the home screen and home settings, bring a font file of their own. They get a small change to use the chosen font. Kia's two screens have lower lines than the rest, so they get a version of the font fitted to those. With the factory font set, they open their own file as before.

The list of fonts comes from [Fontsource](https://fontsource.org), the font files from [Google Fonts](https://fonts.google.com). Neither needs an account, and the app sends nothing but the request for the list or the font. Each font has its own license, shown next to its name.

| Folder | |
| --- | --- |
| `app` | the app |
| `package` | the NEMESIS package, and the one place for the version |
| `package/bin` | the LivePatch tool that makes the changed font files and lists, and the script the app runs through NEMESIS |
| `package/files/porter` | the changes to the three factory apps, with the names and fingerprints NEMESIS finds the place by. No factory code |
| `tools/icon.py` | draws the icon (needs Pillow) |

## Build

With Python 3, JDK 21 and the Android SDK (platform 36, build tools 36.1.0):

```
python build.py --new-key
```

The packages land in `dist`. `ANDROID_HOME` and `JAVA_HOME`, or `--sdk` and `--jdk`, say where the tools are. `--new-key` makes a signing key of your own in `keys` the first time. The car only updates an app signed with the same key, so uninstall the released one before you install your own.

## License and credits

Font Picker is copyright (C) 2026 Alex Kozler. It is free software: you can redistribute it and/or modify it under the terms of the [GNU Affero General Public License](LICENSE) as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the license for more details.

The license covers Font Picker's own work. The factory apps that `package/files/porter` describes belong to the car maker, and each font keeps its own license.

Font Picker relies on [NEMESIS](https://github.com/xwtk/hmg_nemesis) by xwtk.
