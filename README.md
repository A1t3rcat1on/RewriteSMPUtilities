# Rewrite SMP Utilities — V5

Target: Minecraft 26.2, Fabric, Java 25. Requires Simple Voice Chat 2.6.19+ on the server for voice muting.

All commands require moderator/operator permission. Player arguments accept usernames and selectors including `@a`, `@s`, `@p`, and `@r`.

## Commands

- `/rwimmortal <player|selector>` — toggle silent death prevention; saved by UUID.
- `/rwnick <player|selector> <nickname>` — set a nickname; saved by UUID.
- `/rwrandomnick <player|selector>` — assign a random nickname from the config pool.
- `/rwresetnick <player|selector>` — remove nicknames.
- `/rwfreeze <player|selector>` — freeze position while camera rotation remains possible; session-only.
- `/rwdeathkick <on|off>` — kick non-operators on death; defaults off.
- `/rwbroadcast <message>` — send a red broadcast to everyone.
- `/rwchat mute <player|selector>` — block a player's text chat.
- `/rwchat unmute <player|selector>` — restore text chat.
- `/rwvc mute <player|selector>` — block a player's Simple Voice Chat microphone packets.
- `/rwvc unmute <player|selector>` — restore voice chat.

Chat and voice mutes are stored by UUID in `config/rewritesmp_utilities/player-state.txt` and persist through restarts. The chat mute affects player chat messages; system messages and broadcasts still appear. Voice muting requires Simple Voice Chat installed and enabled on the server and clients.

The nickname pool is copied to `config/rewritesmp_utilities/random-nicks.txt` on first startup. Edit it to customize random names. Names containing Jxlt or Alt3rcat1on are excluded.

## Build

GitHub Actions builds with Java 25 and uploads `RewriteSMPUtilitiesV5.jar` as artifact `RewriteSMPUtilitiesV5`.
