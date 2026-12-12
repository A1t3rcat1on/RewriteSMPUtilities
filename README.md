# Rewrite SMP Utilities — focused Fabric source

Target: Minecraft 26.2, Fabric, Java 25.

## Commands
All commands require operator permission level 2 and target an online player.

- `/immortal <player>` — toggles death prevention for that player; saved by UUID.
- `/nick <player> <nickname>` — sets a tab-list nickname (3–16 letters, digits, or underscores); saved by UUID.
- `/randomnick <player>` — chooses a nickname from `config/rewritesmp_utilities/random-nicks.txt`.
- `/resetnick <player>` — restores the normal tab-list name.
- `/freeze <player>` — toggles a position lock. Freeze is session-only and clears on reconnect/server restart.

The nickname pool is copied to `config/rewritesmp_utilities/random-nicks.txt` on first startup. Edit it to customize random names.

## Build with Java 25

The GitHub Actions workflow in `.github/workflows/build.yml` installs Temurin JDK 25 and Gradle 9.5.1, then runs `gradle clean build`. Push this project to a GitHub repository and run the **Build Rewrite SMP Utilities (Java 25)** workflow from the Actions tab. The resulting JAR is uploaded as a workflow artifact.

## Important status

This is source code, not a prebuilt JAR. It has not been compiled or tested in this environment. Nicknames currently affect the tab list only; they do not replace authenticated usernames or guarantee nickname display in every chat/mod UI. Freeze is implemented as a server-side position lock. Test on a copy of the server before using it on the live SMP.
