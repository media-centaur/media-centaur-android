# Changelog

User-facing release notes for the Media Centaur TV app. Each `## v<version>`
section is the text of that release's GitHub Release page; the release
workflow refuses a tag without one. Internal changes stay in the git history.

## v0.4.5 — 2026-12-08

This version needs Media Centaur 2.20.7 or newer on the computer. Update Media Centaur first: against an older version the app reports that the address isn't Media Centaur.

### New

- **A wrong address that reaches something else says so.** If the address you typed belongs to another device or program, such as your router, the app used to show that device's page with no way back. It now shows "This address isn't Media Centaur" with a button to change the address.

### Improved

- **Links to other sites open in the device's browser.** A link that leads off Media Centaur, such as one to GitHub, used to open inside the app, where Back closed the app. On a TV with no browser the link does nothing.

### Fixed

- **An address that leads to a site with an untrusted certificate no longer leaves a black screen.** The app shows its "Can't reach Media Centaur" screen, where you can change the address.
- **Removing a player while its app is open stops the app's reconnecting.** The app shows the pairing page and waits there, instead of trying to connect again and again for as long as it stayed open.
- **A subtitle line that reads as a number or as "yes" or "no" is reported as text.**
- **Media addresses in the device's log no longer include their access token.**

## v0.4.4 — 2026-12-07

### Fixed

- **You can see which button the remote is on.** On the app's own screens (the one for an install that can't be reached, and the one that asks for its address) the focused button had no visible highlight on a TV. It now turns white.

## v0.4.3 — 2026-12-06

### New

- **A screen of its own when the install can't be reached.** If the computer running Media Centaur doesn't answer, the app now says so, with the address it tried, instead of the browser's error page or a black screen. It keeps trying by itself and opens as soon as the install answers. **Try again** retries at once, and **Change address** lets you correct a mistyped address, which until now meant clearing the app's data.
- **A film pauses when you leave the app.** Pressing Home, switching to another app or turning the screen off pauses what is playing, and the install shows the device as disconnected straight away. Come back and it is where you left it, paused.
- **The app's log reaches the install.** The app's own log lines (page loads, connections, failures) now appear in the install's log under the player, so a problem on the device can be read on the computer. Needs the Media Centaur release after 2.20.5.

### Fixed

- **Two connections can no longer cut each other off.** When the install replaces the app's connection with a newer one, the app no longer reconnects by itself, which is what let two connections evict each other every second. It connects again when you next open a page or return to the app.
- **Leaving the app while it was still connecting no longer disturbs the next launch's connection.**
- **Changing the device's font size or language during a film no longer restarts the app.**
- **The address screen fits a phone's width.**

## v0.4.2 — 2026-12-06

### Fixed

- **Playback controls no longer stop working after the app was opened without a connection.** If you opened the app while your Media Centaur install could not be reached (the phone's Wi-Fi off, say), left it, and opened it again, the app held two connections to the install that kept cutting each other off. Skip Intro, seeking and Back then did nothing about half the time, a film could take several presses to start or stop, and subtitles stopped updating. The app now holds one connection.

## v0.4.1 — 2026-11-08

### Fixed

- **Reconnecting no longer doubles the app's playback updates.** Each time the app reconnected to your Media Centaur install during a film, it started sending the position and other player updates one more time over.
- **Other apps on the device can no longer change which install the app connects to.** The release app used to accept a new host address from any other app on the device. It now uses only the address you type into the app.

## v0.4.0 — 2026-11-08

### New

- **The app wears the centaur.** The launcher icon is Media Centaur's centaur in cream on navy, shaped to whatever your launcher uses (circle, squircle, themed); the TV's banner shows the centaur beside the name.
- **The phone browses upright and plays in landscape.** On a phone the app now stays portrait while you browse and turns to landscape for the length of a film or an episode, as video apps do; a tablet follows how it is held. A TV is unchanged. The page reaches into the camera cutout, so nothing is wasted at the edge. With Media Centaur 2.13.0 the phone also gets a bottom bar, finger-sized controls and Back and ten-second skips on the player.

## v0.3.0 — 2026-11-07

### New

- **Your Media Centaur install knows which device this is.** When the app connects, it tells the install its model, Android version and app version, and whether it is a TV, phone or tablet. Settings → Players and Status → Playback show them, so two players with similar names can be told apart. It needs Media Centaur 2.12.0.

## v0.2.0 — 2026-11-07

### New

- **Install it on your phone.** The app now installs and opens on an Android phone as well as a TV, from the same APK, and plays your library over Wi-Fi. Pair it once with your Media Centaur install, as on a TV. The phone's status and navigation bars are hidden while the app is open; swipe from the edge to show them for a moment.
- **Fill width.** When you choose **Fill width** in the player's menu, the picture is enlarged to the screen's width, for films with black bars inside the picture itself. It needs Media Centaur 2.11.0.

### Improved

- **The screen stays on.** While the app is in front, the TV or phone no longer dims or sleeps partway through a film.

### Fixed

- **Videos the device cannot decode in hardware now play.** Some files, such as AV1 on a phone without an AV1 decoder or some older MPEG-4 releases, played their sound over a black picture. They now play, decoded in software.
- **The app keeps playing through a theme change.** Switching between light and dark mode, or resizing the app's window, restarted the app and stopped the film. The film now keeps playing.
- **Opening the app again no longer opens a second copy.** In some cases, opening the app while it was already running started a second copy behind the first. Both took turns controlling playback, and the screen could go black. Now the open app is brought to the front.

## v0.1.2 — 2026-10-25

### Fixed

- **Back leaves the app.** Pressing Back from the main menu now returns to the TV's home screen, as in any other TV app; before, Back only moved between the page and the menu. On the pairing page, Back leaves straight away.

## v0.1.1 — 2026-10-24

### Fixed

- **The picture keeps its shape.** A 4:3 episode, or any video that is not the screen's 16:9, was stretched to fill the screen. It now plays at its own proportions, as large as fits, with black bars at the sides or above and below.

## v0.1.0 — 2026-10-23

### New

- **First release.** An Android TV app for a Media Centaur install on the same network: it shows the install's own pages, driven by the TV's remote, and plays the library's files with its built-in player at the panel's native resolution and HDR. Pair it once from the install's Settings → Players; progress, resume, the next episode and the finish prompt work as they do on the computer, under the profile picked on the TV.
