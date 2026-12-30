# Rewrite SMP Utilities — V6

Target: Minecraft 26.4.1, Fabric, Java 25.

All commands require moderator/operator permission. Player arguments accept usernames and selectors including `@a`, `@s`, `@p`, and `@r`.

## Commands

- `/rwimmortal <player|selector>` — toggle silent death prevention; saved by UUID.
- `/rwnick <player|selector> <nickname>` — set a nickname; saved by UUID.
- `/rwrandomnick <player|selector>` — assign a random nickname from the config pool.
- `/rwresetnick <player|selector>` — remove nicknames.
- `/rwfreeze <player|selector>` — freeze position while camera rotation remains possible; session-only.
- `/rwdeathkick <on|off>` — kick non-operators on death; defaults off.
- `/rwbroadcast <message>` — send a red broadcast to everyone.
- `/rwchat mute <player|selector>` — block a player's text chat while they continue seeing chat and broadcasts.
- `/rwchat unmute <player|selector>` — restore text chat.
- `/rwrecording <on|off> [players]` — enable or disable the recording chat filter for yourself or selected players. Recording players only see death, kill, and leave messages; ordinary chat and broadcasts are hidden from them.

Chat mute, recording mode, immortality, and nicknames are stored by UUID in `config/rewritesmp_utilities/player-state.txt` and persist through restarts. Freeze is session-only. Death-kick state is stored in `config/rewritesmp_utilities/death-kick.txt`.

The nickname pool is copied to `config/rewritesmp_utilities/random-nicks.txt` on first startup. Edit it to customize random names. Names containing Jxlt or Alt3rcat1on are excluded.

## Build

GitHub Actions builds with Java 25 and packages `RewriteSMPUtilitiesV6.jar` inside `RewriteSMPUtilitiesV6.zip`.
