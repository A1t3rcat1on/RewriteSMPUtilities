package com.rewritesmp.utilities;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/** Five focused server utilities for Rewrite SMP. */
public final class RewriteSMPUtilities implements ModInitializer {
    private static final String MOD_ID = "rewritesmp_utilities";
    private static final Logger LOGGER = Logger.getLogger(MOD_ID);
    private static final Path DATA = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
    private static final Set<UUID> IMMORTAL = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> FROZEN = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, String> NICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, FreezePosition> FREEZE_POSITIONS = new ConcurrentHashMap<>();
    private static final Random RANDOM = new Random();
    private static List<String> nicknamePool = List.of();
    private static volatile boolean deathKickEnabled = false;

    private record FreezePosition(double x, double y, double z, float yaw, float pitch) {}

    @Override
    public void onInitialize() {
        try {
            Files.createDirectories(DATA);
            copyDefault("random-nicks.txt");
            Path poolFile = DATA.resolve("random-nicks.txt");
            if (Files.exists(poolFile)) {
                nicknamePool = Files.readAllLines(poolFile, StandardCharsets.UTF_8).stream()
                        .map(String::trim)
                        .filter(RewriteSMPUtilities::validNickname)
                        .distinct()
                        .toList();
            }
            loadState();
            loadDeathKickSetting();
        } catch (IOException e) {
            LOGGER.severe("Could not initialize Rewrite SMP Utilities data: " + e.getMessage());
        }

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            saveState();
            FROZEN.clear();
            FREEZE_POSITIONS.clear();
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            applyNickname(player);
            // Freeze is intentionally session-only and never survives reconnecting.
            FROZEN.remove(player.getUUID());
            FREEZE_POSITIONS.remove(player.getUUID());
        });

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (entity instanceof ServerPlayer player && IMMORTAL.contains(player.getUUID())) {
                player.setHealth(1.0F);
                return false;
            }
            return true;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player && deathKickEnabled
                    && !player.permissions().hasPermission(Permissions.COMMANDS_MODERATOR)) {
                player.connection.disconnect(Component.literal("You died and were kicked from the server. You are not banned and may rejoin."));
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                if (!FROZEN.contains(id)) continue;
                FreezePosition pos = FREEZE_POSITIONS.computeIfAbsent(id, ignored ->
                        new FreezePosition(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
                player.setDeltaMovement(Vec3.ZERO);
                player.connection.teleport(pos.x(), pos.y(), pos.z(), player.getYRot(), player.getXRot());
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
            dispatcher.register(Commands.literal("rwimmortal")
                    .requires(RewriteSMPUtilities::isModerator)
                    .then(Commands.argument("player", StringArgumentType.word())
                            .executes(ctx -> toggleImmortal(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

            dispatcher.register(Commands.literal("rwnick")
                    .requires(RewriteSMPUtilities::isModerator)
                    .then(Commands.argument("player", StringArgumentType.word())
                            .then(Commands.argument("nickname", StringArgumentType.word())
                                    .executes(ctx -> setNickname(ctx.getSource(),
                                            StringArgumentType.getString(ctx, "player"),
                                            StringArgumentType.getString(ctx, "nickname"))))));

            dispatcher.register(Commands.literal("rwrandomnick")
                    .requires(RewriteSMPUtilities::isModerator)
                    .then(Commands.argument("player", StringArgumentType.word())
                            .executes(ctx -> randomNickname(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

            dispatcher.register(Commands.literal("rwresetnick")
                    .requires(RewriteSMPUtilities::isModerator)
                    .then(Commands.argument("player", StringArgumentType.word())
                            .executes(ctx -> resetNickname(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

            dispatcher.register(Commands.literal("rwfreeze")
                    .requires(RewriteSMPUtilities::isModerator)
                    .then(Commands.argument("player", StringArgumentType.word())
                            .executes(ctx -> toggleFreeze(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

            dispatcher.register(Commands.literal("rwdeathkick")
                    .requires(RewriteSMPUtilities::isModerator)
                    .then(Commands.argument("state", StringArgumentType.word())
                            .executes(ctx -> setDeathKick(ctx.getSource(), StringArgumentType.getString(ctx, "state")))));
        });

        LOGGER.info("Rewrite SMP Utilities initialized: /rwimmortal, /rwnick, /rwrandomnick, /rwresetnick, /rwfreeze");
    }

    private static boolean isModerator(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR);
    }

    private static int toggleImmortal(CommandSourceStack source, String selector) {
        List<ServerPlayer> targets = findPlayers(source, selector);
        if (targets.isEmpty()) return playerNotOnline(source, selector);
        for (ServerPlayer target : targets) {
            boolean enabled = IMMORTAL.add(target.getUUID());
            if (!enabled) IMMORTAL.remove(target.getUUID());
            log(source, "immortal=" + enabled + " target=" + target.getUUID());
        }
        saveState();
        source.sendSuccess(() -> Component.literal("Toggled immortality for " + targets.size() + " player(s)."), true);
        return targets.size();
    }

        private static int setNickname(CommandSourceStack source, String selector, String nickname) {
        if (!validNickname(nickname)) {
            source.sendFailure(Component.literal("Nickname must be 3-16 characters: letters, numbers, and underscores only; Jxlt/Alt3rcat1on variants are reserved."));
            return 0;
        }
        List<ServerPlayer> targets = findPlayers(source, selector);
        if (targets.isEmpty()) return playerNotOnline(source, selector);
        for (ServerPlayer target : targets) {
            NICKS.put(target.getUUID(), nickname);
            applyNickname(target);
            log(source, "nick target=" + target.getUUID() + " nickname=" + nickname);
        }
        saveState();
        source.sendSuccess(() -> Component.literal("Set nickname for " + targets.size() + " player(s) to " + nickname), true);
        return targets.size();
    }

        private static int randomNickname(CommandSourceStack source, String selector) {
        List<ServerPlayer> targets = findPlayers(source, selector);
        if (targets.isEmpty()) return playerNotOnline(source, selector);
        if (nicknamePool.isEmpty()) {
            source.sendFailure(Component.literal("The nickname pool is empty. Check config/rewritesmp_utilities/random-nicks.txt."));
            return 0;
        }
        for (ServerPlayer target : targets) {
            String nickname = nicknamePool.get(RANDOM.nextInt(nicknamePool.size()));
            NICKS.put(target.getUUID(), nickname);
            applyNickname(target);
            log(source, "randomnick target=" + target.getUUID() + " nickname=" + nickname);
        }
        saveState();
        source.sendSuccess(() -> Component.literal("Assigned random nicknames to " + targets.size() + " player(s)."), true);
        return targets.size();
    }

        private static int resetNickname(CommandSourceStack source, String selector) {
        List<ServerPlayer> targets = findPlayers(source, selector);
        if (targets.isEmpty()) return playerNotOnline(source, selector);
        for (ServerPlayer target : targets) {
            NICKS.remove(target.getUUID());
            target.setCustomName(null);
            target.setCustomNameVisible(false);
            log(source, "resetnick target=" + target.getUUID());
        }
        saveState();
        source.sendSuccess(() -> Component.literal("Reset nicknames for " + targets.size() + " player(s)."), true);
        return targets.size();
    }

        private static int toggleFreeze(CommandSourceStack source, String selector) {
        List<ServerPlayer> targets = findPlayers(source, selector);
        if (targets.isEmpty()) return playerNotOnline(source, selector);
        for (ServerPlayer target : targets) {
            boolean enabled;
            if (FROZEN.add(target.getUUID())) {
                FREEZE_POSITIONS.put(target.getUUID(), new FreezePosition(target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot()));
                target.setDeltaMovement(Vec3.ZERO);
                enabled = true;
            } else {
                FROZEN.remove(target.getUUID());
                FREEZE_POSITIONS.remove(target.getUUID());
                enabled = false;
            }
            target.sendSystemMessage(Component.literal(enabled ? "You have been frozen." : "You have been unfrozen.").withStyle(ChatFormatting.YELLOW));
            log(source, "freeze=" + enabled + " target=" + target.getUUID());
        }
        source.sendSuccess(() -> Component.literal("Toggled freeze for " + targets.size() + " player(s)."), true);
        return targets.size();
    }

    private static int setDeathKick(CommandSourceStack source, String state) {
        if (!state.equalsIgnoreCase("on") && !state.equalsIgnoreCase("off")) {
            source.sendFailure(Component.literal("Usage: /rwdeathkick <on|off>"));
            return 0;
        }
        deathKickEnabled = state.equalsIgnoreCase("on");
        saveDeathKickSetting();
        boolean enabled = deathKickEnabled;
        source.sendSuccess(() -> Component.literal("Death kick " + (enabled ? "enabled" : "disabled") + ". Operators are exempt; kicked players are not banned."), true);
        log(source, "deathkick=" + enabled);
        return 1;
    }

        private static boolean validNickname(String nickname) {
        if (!nickname.matches("[A-Za-z0-9_]{3,16}")) return false;
        String normalized = nickname.toLowerCase(java.util.Locale.ROOT);
        return !normalized.contains("jxlt") && !normalized.contains("alt3rcat1on");
    }

        private static int playerNotOnline(CommandSourceStack source, String name) {
        source.sendFailure(Component.literal("Player is not online: " + name));
        return 0;
    }

    private static List<ServerPlayer> findPlayers(CommandSourceStack source, String selector) {
        List<ServerPlayer> online = source.getServer().getPlayerList().getPlayers();
        return switch (selector.toLowerCase(java.util.Locale.ROOT)) {
            case "@a" -> List.copyOf(online);
            case "@s" -> source.getEntity() instanceof ServerPlayer player ? List.of(player) : List.of();
            case "@p" -> online.stream().min(java.util.Comparator.comparingDouble(player -> player.distanceToSqr(source.getPosition()))).map(List::of).orElseGet(List::of);
            case "@r" -> online.isEmpty() ? List.of() : List.of(online.get(RANDOM.nextInt(online.size())));
            default -> {
                ServerPlayer player = source.getServer().getPlayerList().getPlayerByName(selector);
                yield player == null ? List.of() : List.of(player);
            }
        };
    }

    private static void loadDeathKickSetting() {
        Path file = DATA.resolve("death-kick.txt");
        try {
            if (Files.exists(file)) deathKickEnabled = Files.readString(file, StandardCharsets.UTF_8).trim().equalsIgnoreCase("on");
        } catch (IOException e) {
            LOGGER.warning("Could not load death-kick setting: " + e.getMessage());
        }
    }

    private static void saveDeathKickSetting() {
        try {
            Files.writeString(DATA.resolve("death-kick.txt"), deathKickEnabled ? "on" : "off", StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warning("Could not save death-kick setting: " + e.getMessage());
        }
    }

        private static void applyNickname(ServerPlayer player) {
        String nickname = NICKS.get(player.getUUID());
        player.setCustomName(nickname == null ? null : Component.literal(nickname)); player.setCustomNameVisible(nickname != null);
    }

    private static void copyDefault(String filename) throws IOException {
        Path destination = DATA.resolve(filename);
        if (Files.exists(destination)) return;
        try (InputStream input = RewriteSMPUtilities.class.getClassLoader().getResourceAsStream(filename)) {
            if (input != null) Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void loadState() {
        Path file = DATA.resolve("player-state.txt");
        if (!Files.exists(file)) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] parts = line.split("\\t", 3);
                if (parts.length < 2) continue;
                UUID id = UUID.fromString(parts[1]);
                if (parts[0].equals("nick") && parts.length == 3 && validNickname(parts[2])) NICKS.put(id, parts[2]);
                if (parts[0].equals("immortal")) IMMORTAL.add(id);
            }
        } catch (Exception e) {
            LOGGER.warning("Could not load player state: " + e.getMessage());
        }
    }

    private static void saveState() {
        try {
            List<String> lines = new ArrayList<>();
            NICKS.forEach((id, nickname) -> lines.add("nick\t" + id + "\t" + nickname));
            IMMORTAL.forEach(id -> lines.add("immortal\t" + id));
            Files.write(DATA.resolve("player-state.txt"), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warning("Could not save player state: " + e.getMessage());
        }
    }

    private static void log(CommandSourceStack source, String action) {
        try {
            Files.writeString(DATA.resolve("admin-actions.log"), "[" + new Date() + "] "
                            + source.getTextName() + " " + action + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warning("Could not write admin log: " + e.getMessage());
        }
    }
}