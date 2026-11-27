package com.orbital;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public final class Util {
    private Util() {}

    private static final class Task {
        int ticks;
        final Runnable action;

        Task(int ticks, Runnable action) {
            this.ticks = ticks;
            this.action = action;
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> ADDED = new ArrayList<>();

    public static void later(int ticks, Runnable action) {
        ADDED.add(new Task(ticks, action));
    }

    public static void tick() {
        TASKS.addAll(ADDED);
        ADDED.clear();
        Iterator<Task> it = TASKS.iterator();
        while (it.hasNext()) {
            Task task = it.next();
            if (--task.ticks <= 0) {
                it.remove();
                try {
                    task.action.run();
                } catch (Exception e) {
                    System.err.println("[Orbital] Task failed: " + e);
                }
            }
        }
    }

    public static void clear() {
        TASKS.clear();
        ADDED.clear();
    }

    /** Runs a vanilla command as the server, inside the given dimension. */
    public static void run(ServerLevel level, String format, Object... args) {
        MinecraftServer server = level.getServer();
        String command = "execute in " + dimension(level) + " run " + String.format(Locale.ROOT, format, args);
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    public static String dimension(ServerLevel level) {
        return level.dimension().identifier().toString();
    }

    public static void tell(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal("[Orbital] " + message));
    }

    public static boolean isImmortal(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || !OrbitalMod.data.flag("immortality")) return false;
        return OrbitalMod.data.immortalPlayers.contains(player.getStringUUID())
                || Items_.type(player.getMainHandItem()) == OrbitalType.IMMORTALITY
                || Items_.type(player.getOffhandItem()) == OrbitalType.IMMORTALITY;
    }

    /** Creative and spectator players are never targeted. */
    public static boolean untouchable(LivingEntity entity) {
        return entity instanceof ServerPlayer p && (p.isCreative() || p.isSpectator());
    }

    public static void kill(ServerLevel level, LivingEntity target) {
        if (!target.isAlive() || untouchable(target)) return;
        if (isImmortal(target)) {
            target.setHealth(1.0F);
            return;
        }
        run(level, "kill %s", target.getStringUUID());
    }
}
