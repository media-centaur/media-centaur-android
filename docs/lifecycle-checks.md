# Lifecycle checks on a device

The app holds one player channel and one mpv for as long as it is in use,
and ends both with the activity that owns them. On 2026-12-04 it did not:
an activity left with Back while its page was still loading opened a
channel half a minute later that nothing stopped, and the next launch's
channel and that one evicted each other on the host every second.

The unit tests cover the channel's decisions (`ChannelStateTest`) and its
wiring against a real WebSocket server (`ChannelTest`). Nothing automated
drives a real activity through its lifecycle: that needs a device or an
emulator, and the emulator needs hardware virtualization on the build
machine. Until such a test exists, run these by hand after a change to
`MainActivity`, `Shell`, `Channel` or `Player`, on a debug build against
a development host, reading `mc-tv log` (or logcat under the tag
`MediaCentaur`) and the host's log.

| Check | Do | Expect |
|---|---|---|
| One channel | Launch. | One `channel: up`; the host shows the player connected once. |
| Back leaves cleanly | Press Back from the home page until the app closes; launch again. | The activity is destroyed with no exception; the new launch opens one channel. |
| The 2026-12-04 sequence | Turn Wi-Fi off, launch, press Back while the screen for an unreachable host shows, turn Wi-Fi on, launch. | One channel. No `closed (1000 replaced)` in the app's log and no rival-channel warning on the host's Status page. |
| Replaced stays down | Have the host evict the channel (connect a second client as the same player). | The app logs `closed (1000 replaced)` and opens no new channel until a page loads. |
| Leaving the foreground | Start a viewing, press Home, return within a minute. | The viewing pauses and the channel closes at once; on return one channel opens and the viewing is there, paused. |
| Task removed | Start a viewing, remove the app's task from the recents screen, launch again. | No crash; mpv is initialised again; one channel. |
| Rotation and resize | Rotate the device during a viewing. | The same activity, mpv and channel; the picture resizes. |
