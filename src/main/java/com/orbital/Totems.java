package com.orbital;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.UUID;

public final class Totems {
    private Totems() {}

    /** Anyone who hurts a Null Totem holder gets tied to that totem. */
    public static boolean onDamage(LivingEntity entity, DamageSource source, float amount) {
        if (entity instanceof ServerPlayer holder
                && source.getEntity() instanceof ServerPlayer attacker && attacker != holder
                && (Items_.type(holder.getMainHandItem()) == OrbitalType.NULL
                || Items_.type(holder.getOffhandItem()) == OrbitalType.NULL)) {
            OrbitalMod.data.ties.computeIfAbsent(holder.getStringUUID(), k -> new java.util.HashSet<>())
                    .add(attacker.getStringUUID());
            OrbitalMod.data.save();
        }
        return true;
    }

    /** Return false to cancel the death. */
    public static boolean onDeath(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer player)) return true;
        // /kill and the void always work, otherwise players could get stuck forever
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) return true;

        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            OrbitalType type = Items_.type(stack);
            if (type != OrbitalType.STASIS && type != OrbitalType.NULL) continue;

            player.setHealth(1.0F);
            if (!Items_.infinite(stack) && !OrbitalMod.data.flag("infinityAll")) stack.shrink(1);
            popEffects(player);
            // act on the next tick, after the damage has finished processing
            UUID id = player.getUUID();
            ServerLevel level = (ServerLevel) player.level();
            Util.later(1, () -> {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                if (p == null) return;
                if (type == OrbitalType.STASIS) stasis(p);
                else voidTied(p);
            });
            return false;
        }

        if (Util.isImmortal(player)) {
            player.setHealth(1.0F);
            if (OrbitalMod.data.flag("immortalityTotemConsumed") && !OrbitalMod.data.flag("infinityAll")
                    && !OrbitalMod.data.immortalPlayers.contains(player.getStringUUID())) {
                for (InteractionHand hand : InteractionHand.values()) {
                    ItemStack stack = player.getItemInHand(hand);
                    if (Items_.type(stack) == OrbitalType.IMMORTALITY) {
                        if (!Items_.infinite(stack)) {
                            stack.shrink(1);
                            popEffects(player);
                        }
                        break;
                    }
                }
            }
            return false;
        }
        return true;
    }

    private static void popEffects(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        String id = player.getStringUUID();
        Util.run(level, "execute at %s run playsound minecraft:item.totem.use player @a ~ ~ ~", id);
        Util.run(level, "execute at %s run particle minecraft:totem_of_undying ~ ~1 ~ 0.5 1 0.5 0.4 80", id);
        Util.run(level, "effect give %s minecraft:regeneration 10 1", id);
        Util.run(level, "effect give %s minecraft:absorption 5 1", id);
        Util.run(level, "effect give %s minecraft:fire_resistance 40 0", id);
    }

    private static void stasis(ServerPlayer player) {
        OrbitalData.Loc loc = OrbitalMod.data.destinations.get(player.getStringUUID());
        if (loc == null) {
            Util.tell(player, "No stasis location set. Use a Stasis Rod or /orbital station use <name>.");
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        Util.run(level, "execute in %s run tp %s %f %f %f",
                loc.dimension(), player.getStringUUID(), loc.x(), loc.y(), loc.z());
    }

    private static void voidTied(ServerPlayer holder) {
        Set<String> tied = OrbitalMod.data.ties.remove(holder.getStringUUID());
        OrbitalMod.data.save();
        if (tied == null) return;
        for (String id : tied) {
            ServerPlayer target = ((ServerLevel) holder.level()).getServer().getPlayerList()
                    .getPlayer(UUID.fromString(id));
            if (target == null || target == holder || !target.isAlive() || Util.untouchable(target)) continue;
            if (Util.isImmortal(target)) {
                target.setHealth(1.0F);
                continue;
            }
            ServerLevel level = (ServerLevel) target.level();
            Util.tell(target, "The Null Totem drags you into the void.");
            Util.run(level, "tp %s %f %d %f", id, target.getX(), level.getMinY() - 100, target.getZ());
        }
    }
}
