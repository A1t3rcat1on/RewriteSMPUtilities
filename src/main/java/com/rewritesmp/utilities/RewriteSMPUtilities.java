package com.rewritesmp.utilities;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** Focused Fabric implementation of the five requested Rewrite SMP utilities. */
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
    private static MinecraftServer server;

    private record FreezePosition(double x, double y, double z, float yaw, float pitch) { }

    @Override
    public void onInitialize() {
        try {
            Files.createDirectories(DATA);
            copyDefault("random-nicks.txt");
            nicknamePool = Files.readAllLines(DATA.resolve("random-nicks.txt"), StandardCharsets.UTF_8)
                    .stream().map(String::trim)
                    .filter(n -> n.matches("[A-Za-z0-9_]{3,16}"))
                    .distinct().toList();
            loadState();
        } catch (IOException e) {
            LOGGER.severe("Could not initialize Rewrite SMP Utilities data: " + e.getMessage());
        }

        ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            saveState();
            server = null;
            FROZEN.clear();
            FREEZE_POSITIONS.clear();
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> {
            ServerPlayerEntity player = handler.getPlayer();
            applyNickname(player);
            // A freeze is session-only: players never remain frozen after reconnecting.
            FROZEN.remove(player.getUuid());
            FREEZE_POSITIONS.remove(player.getUuid());
        });

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity player && IMMORTAL.contains(player.getUuid())) {
                player.setHealth(1.0F);
                player.sendMessage(Text.literal("Immortality prevented your death.").formatted(Formatting.GOLD));
                return false;
            }
            return true;
        });

        ServerTickEvents.END_SERVER_TICK.register(s -> {
            for (ServerPlayerEntity player : s.getPlayerManager().getPlayerList()) {
                UUID id = player.getUuid();
                if (!FROZEN.contains(id)) continue;
                FreezePosition pos = FREEZE_POSITIONS.computeIfAbsent(id,
                        ignored -> new FreezePosition(player.getX(), player.getY(), player.getZ(), player.getYaw(), player.getPitch()));
                player.requestTeleport(pos.x(), pos.y(), pos.z());
                player.setVelocity(0.0, 0.0, 0.0);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(literal("immortal").requires(src -> src.hasPermissionLevel(2))
                    .then(argument("player", StringArgumentType.word())
                            .executes(ctx -> toggleImmortal(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
            dispatcher.register(literal("nick").requires(src -> src.hasPermissionLevel(2))
                    .then(argument("player", StringArgumentType.word())
                            .then(argument("nickname", StringArgumentType.word())
                                    .executes(ctx -> setNickname(ctx.getSource(),
                                            StringArgumentType.getString(ctx, "player"),
                                            StringArgumentType.getString(ctx, "nickname"))))));
            dispatcher.register(literal("randomnick").requires(src -> src.hasPermissionLevel(2))
                    .then(argument("player", StringArgumentType.word())
                            .executes(ctx -> randomNickname(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
            dispatcher.register(literal("resetnick").requires(src -> src.hasPermissionLevel(2))
                    .then(argument("player", StringArgumentType.word())
                            .executes(ctx -> resetNickname(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
            dispatcher.register(literal("freeze").requires(src -> src.hasPermissionLevel(2))
                    .then(argument("player", StringArgumentType.word())
                            .executes(ctx -> toggleFreeze(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
        });

        LOGGER.info("Rewrite SMP Utilities initialized. Commands: /immortal, /nick, /randomnick, /resetnick, /freeze");
    }

    private static int toggleImmortal(ServerCommandSource source, String targetName) {
        ServerPlayerEntity target = findPlayer(targetName);
        if (target == null) return playerNotOnline(source, targetName);
        boolean enabled;
        if (IMMORTAL.add(target.getUuid())) enabled = true;
        else { IMMORTAL.remove(target.getUuid()); enabled = false; }
        saveState();
        boolean result = enabled;
        source.sendFeedback(() -> Text.literal("Immortality " + (result ? "enabled" : "disabled") + " for " + target.getName().getString()), true);
        log(source, "immortal=" + enabled + " target=" + target.getUuid());
        return 1;
    }

    private static int setNickname(ServerCommandSource source, String targetName, String nickname) {
        if (!validNickname(nickname)) {
            source.sendError(Text.literal("Nickname must be 3-16 characters: letters, numbers, and underscores only."));
            return 0;
        }
        ServerPlayerEntity target = findPlayer(targetName);
        if (target == null) return playerNotOnline(source, targetName);
        NICKS.put(target.getUuid(), nickname);
        applyNickname(target);
        saveState();
        source.sendFeedback(() -> Text.literal("Set " + target.getName().getString() + "'s nickname to " + nickname), true);
        log(source, "nick target=" + target.getUuid() + " nickname=" + nickname);
        return 1;
    }

    private static int randomNickname(ServerCommandSource source, String targetName) {
        ServerPlayerEntity target = findPlayer(targetName);
        if (target == null) return playerNotOnline(source, targetName);
        if (nicknamePool.isEmpty()) {
            source.sendError(Text.literal("The nickname pool is empty. Check config/rewritesmp_utilities/random-nicks.txt."));
            return 0;
        }
        String nickname = nicknamePool.get(RANDOM.nextInt(nicknamePool.size()));
        NICKS.put(target.getUuid(), nickname);
        applyNickname(target);
        saveState();
        source.sendFeedback(() -> Text.literal("Random nickname for " + target.getName().getString() + ": " + nickname), true);
        log(source, "randomnick target=" + target.getUuid() + " nickname=" + nickname);
        return 1;
    }

    private static int resetNickname(ServerCommandSource source, String targetName) {
        ServerPlayerEntity target = findPlayer(targetName);
        if (target == null) return playerNotOnline(source, targetName);
        NICKS.remove(target.getUuid());
        target.setPlayerListName(null);
        saveState();
        source.sendFeedback(() -> Text.literal("Reset nickname for " + target.getName().getString()), true);
        log(source, "resetnick target=" + target.getUuid());
        return 1;
    }

    private static int toggleFreeze(ServerCommandSource source, String targetName) {
        ServerPlayerEntity target = findPlayer(targetName);
        if (target == null) return playerNotOnline(source, targetName);
        boolean enabled;
        if (FROZEN.add(target.getUuid())) {
            FREEZE_POSITIONS.put(target.getUuid(), new FreezePosition(target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch()));
            enabled = true;
        } else {
            FROZEN.remove(target.getUuid());
            FREEZE_POSITIONS.remove(target.getUuid());
            enabled = false;
        }
        boolean result = enabled;
        source.sendFeedback(() -> Text.literal("Freeze " + (result ? "enabled" : "disabled") + " for " + target.getName().getString()), true);
        target.sendMessage(Text.literal(result ? "You have been frozen." : "You have been unfrozen.").formatted(Formatting.YELLOW));
        log(source, "freeze=" + enabled + " target=" + target.getUuid());
        return 1;
    }

    private static boolean validNickname(String nickname) {
        return nickname.matches("[A-Za-z0-9_]{3,16}");
    }

    private static int playerNotOnline(ServerCommandSource source, String name) {
        source.sendError(Text.literal("Player is not online: " + name));
        return 0;
    }

    private static ServerPlayerEntity findPlayer(String name) {
        return server == null ? null : server.getPlayerManager().getPlayer(name);
    }

    private static void applyNickname(ServerPlayerEntity player) {
        String nickname = NICKS.get(player.getUuid());
        player.setPlayerListName(nickname == null ? null : Text.literal(nickname));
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
                if (parts[0].equals("nick") && parts.length == 3) NICKS.put(id, parts[2]);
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

    private static void log(ServerCommandSource source, String action) {
        try {
            Files.writeString(DATA.resolve("admin-actions.log"), "[" + new Date() + "] " + source.getName() + " " + action + System.lineSeparator(),
                    StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warning("Could not write admin log: " + e.getMessage());
        }
    }
}
