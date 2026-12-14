# Rewrite SMP Utilities

Target: Minecraft 26.2, Fabric, Java 25.

## Commands

Every command from this mod starts with `/rw`, so type `/rw` in chat to find the mod's commands through autocomplete. All commands require operator/moderator permission and target an online player.

- `/rwimmortal <player>` — toggles death prevention for that player; saved by UUID.
- `/rwnick <player> <nickname>` — sets a custom name (3–16 letters, digits, or underscores); saved by UUID.
- `/rwrandomnick <player>` — chooses a nickname from `config/rewritesmp_utilities/random-nicks.txt`.
- `/rwresetnick <player>` — removes the custom nickname.
- `/rwfreeze <player>` — toggles a position lock. Freeze is session-only and clears on reconnect/server restart.

The nickname pool is copied to `config/rewritesmp_utilities/random-nicks.txt` on first startup. Edit it to customize random names.

## Build

The GitHub Actions workflow in `.github/workflows/build.yml` builds with Java 25 and uploads the JAR as a workflow artifact. Open the repository's Actions tab, select the latest successful build, and download its artifact.
