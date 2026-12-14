# Rewrite SMP Utilities — V3

Target: Minecraft 26.2, Fabric, Java 25.

## Commands

All commands require moderator/operator permission. Player arguments accept an online username or selector:

- `@a` — all online players
- `@s` — command executor (player only)
- `@p` — nearest online player
- `@r` — one random online player

Commands:
- `/rwimmortal <player|selector>` — toggle silent death prevention; saved by UUID.
- `/rwnick <player|selector> <nickname>` — set a nickname (3–16 letters, digits, or underscores); saved by UUID.
- `/rwrandomnick <player|selector>` — assign random nicknames from the config pool.
- `/rwresetnick <player|selector>` — remove nicknames.
- `/rwfreeze <player|selector>` — lock position while allowing camera rotation; session-only.
- `/rwdeathkick <on|off>` — kick non-operators when they die. This is a kick, not a ban; players can rejoin. Setting persists across restarts and defaults to off.

The nickname pool is copied to `config/rewritesmp_utilities/random-nicks.txt` on first startup. Edit it to customize random names. Names containing Jxlt or Alt3rcat1on are excluded.

## Build

GitHub Actions builds with Java 25 and uploads the main JAR as the artifact `RewriteSMPUtilitiesV3.zip`.
