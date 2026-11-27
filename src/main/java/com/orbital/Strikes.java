package com.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What each rod does when it is reeled in. */
public final class Strikes {
    private Strikes() {}

    /** victim -> id of its newest thorns curse, so curses never stack */
    private static final Map<UUID, Integer> THORNS = new HashMap<>();
    private static int thornsCounter;

    public static void fire(OrbitalType type, ServerPlayer caster, ServerLevel level, Vec3 at, Entity hooked) {
        OrbitalData data = OrbitalMod.data;
        switch (type) {
            case BOSS -> boss(level, at, data.number("wardens"));
            case NUKE -> nuke(level, at, data);
            case STAB -> stab(level, at, data);
            case RAILGUN -> railgun(caster, level, at, hooked);
            case MAFIA -> {
                Util.run(level, "particle minecraft:large_smoke %f %f %f 2 1 2 0.05 200 force", at.x, at.y + 1, at.z);
                Util.run(level, "playsound minecraft:entity.generic.explode player @a %f %f %f 3 1.6", at.x, at.y, at.z);
                targets(caster, level, at, hooked).forEach(t -> Util.kill(level, t));
            }
            case THORNS -> {
                Set<LivingEntity> found = targets(caster, level, at, hooked);
                found.forEach(t -> thorns(level, t));
                Util.tell(caster, "Cursed " + found.size() + " target(s) with thorns.");
            }
            case WOLF -> wolves(caster, level, at, data.number("wolves"));
            case STASIS_ROD -> {
                data.destinations.put(caster.getStringUUID(),
                        new OrbitalData.Loc(Util.dimension(level), at.x, at.y + 0.5, at.z));
                data.save();
                Util.tell(caster, String.format("Stasis location set to %.0f %.0f %.0f", at.x, at.y, at.z));
            }
            case NULL_ROD -> {
                int count = 0;
                for (LivingEntity target : targets(caster, level, at, hooked)) {
                    if (target instanceof ServerPlayer player) {
                        data.ties.computeIfAbsent(caster.getStringUUID(), k -> new HashSet<>())
                                .add(player.getStringUUID());
                        Util.tell(player, "You have been tied to a Null Totem...");
                        count++;
                    }
                }
                data.save();
                Util.tell(caster, "Tied " + count + " player(s) to your Null Totem.");
            }
            default -> {
            }
        }
    }

    /** Living things near the hook (plus whatever is hooked), never the caster or their pets. */
    private static Set<LivingEntity> targets(ServerPlayer caster, ServerLevel level, Vec3 at, Entity hooked) {
        double r = OrbitalMod.data.number("killRadius");
        AABB box = new AABB(at.x - r, at.y - r, at.z - r, at.x + r, at.y + r, at.z + r);
        Set<LivingEntity> found = new LinkedHashSet<>(level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.position().distanceTo(at) <= r));
        if (hooked instanceof LivingEntity living) found.add(living);
        found.removeIf(e -> !valid(caster, e));
        return found;
    }

    private static boolean valid(ServerPlayer caster, LivingEntity e) {
        if (e == caster || !e.isAlive() || Util.untouchable(e)) return false;
        if (e.getType() == EntityType.ARMOR_STAND) return false;
        return !(e instanceof TamableAnimal pet && pet.isOwnedBy(caster));
    }

    private static void boss(ServerLevel level, Vec3 at, int count) {
        Util.run(level, "summon minecraft:lightning_bolt %f %f %f", at.x, at.y, at.z);
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, count);
            // dig_cooldown stops freshly summoned wardens from burrowing straight away
            Util.run(level, "summon minecraft:warden %f %f %f {PersistenceRequired:1b,"
                            + "Brain:{memories:{\"minecraft:dig_cooldown\":{value:{},ttl:1200L}}}}",
                    at.x + Math.cos(angle) * 3, at.y + 1, at.z + Math.sin(angle) * 3);
        }
    }

    private static void nuke(ServerLevel level, Vec3 at, OrbitalData data) {
        int rings = data.number("nukeRings");
        int perRing = data.number("nukeTntPerRing");
        double y = at.y + data.number("nukeHeight");
        Util.run(level, "summon minecraft:tnt %f %f %f {fuse:80}", at.x, y, at.z);
        for (int ring = 1; ring <= rings; ring++) {
            final int r = ring;
            Util.later(ring * 3, () -> {
                int count = perRing * r;
                for (int i = 0; i < count; i++) {
                    double angle = Math.PI * 2 * i / count;
                    Util.run(level, "summon minecraft:tnt %f %f %f {fuse:80}",
                            at.x + Math.cos(angle) * r * 4, y, at.z + Math.sin(angle) * r * 4);
                }
            });
        }
    }

    /** Drills a round shaft downwards, a few layers per tick. Bedrock is left alone. */
    private static void stab(ServerLevel level, Vec3 at, OrbitalData data) {
        Util.run(level, "summon minecraft:lightning_bolt %f %f %f", at.x, at.y, at.z);
        stabLayers(level, BlockPos.containing(at.x, at.y, at.z), data.number("stabRadius"),
                (int) Math.floor(at.y) + 5);
    }

    private static void stabLayers(ServerLevel level, BlockPos center, int radius, int y) {
        int bottom = level.getMinY();
        for (int n = 0; n < 8 && y >= bottom; n++, y--) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius + 1) continue;
                    BlockPos pos = new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (OrbitalMod.data.flag("blockDamage") && !state.isAir() && !state.is(Blocks.BEDROCK)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            AABB layer = new AABB(center.getX() - radius, y, center.getZ() - radius,
                    center.getX() + radius + 1, y + 1, center.getZ() + radius + 1);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, layer, x -> true)) {
                if (!Util.untouchable(e)) Util.run(level, "damage %s 20 minecraft:explosion", e.getStringUUID());
            }
        }
        Util.run(level, "particle minecraft:explosion_emitter %d %d %d 0 0 0 0 1 force",
                center.getX(), y, center.getZ());
        if (y >= bottom) {
            final int next = y;
            Util.later(1, () -> stabLayers(level, center, radius, next));
        }
    }

    /** Kills everything along the line from the caster to the hook, and around the hook. */
    private static void railgun(ServerPlayer caster, ServerLevel level, Vec3 at, Entity hooked) {
        Vec3 start = new Vec3(caster.getX(), caster.getEyeY(), caster.getZ());
        Vec3 line = at.subtract(start);
        int steps = (int) Math.ceil(line.length());
        Set<LivingEntity> found = targets(caster, level, at, hooked);
        for (int i = 1; i <= steps; i++) {
            Vec3 p = start.add(line.scale((double) i / steps));
            Util.run(level, "particle minecraft:sonic_boom %f %f %f 0 0 0 0 1 force", p.x, p.y, p.z);
            AABB box = new AABB(p.x - 1, p.y - 1, p.z - 1, p.x + 1, p.y + 1, p.z + 1);
            List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, box, e -> valid(caster, e));
            found.addAll(hit);
        }
        Util.run(level, "playsound minecraft:entity.warden.sonic_boom player @a %f %f %f 3 1", start.x, start.y, start.z);
        found.forEach(t -> Util.kill(level, t));
    }

    private static void thorns(ServerLevel level, LivingEntity target) {
        int id = ++thornsCounter;
        THORNS.put(target.getUUID(), id);
        thornsHit(target, id, OrbitalMod.data.number("thornsHits"));
    }

    private static void thornsHit(LivingEntity target, int id, int remaining) {
        Util.later(Math.max(10, OrbitalMod.data.number("thornsInterval")), () -> {
            if (THORNS.getOrDefault(target.getUUID(), -1) != id || remaining <= 0) return;
            // players get a new entity object after respawning; the old one is no longer alive
            if (!target.isAlive() || !(target.level() instanceof ServerLevel now)) {
                THORNS.remove(target.getUUID());
                return;
            }
            Util.run(now, "damage %s %d minecraft:thorns", target.getStringUUID(),
                    OrbitalMod.data.number("thornsDamage"));
            thornsHit(target, id, remaining - 1);
        });
    }

    private static void wolves(ServerPlayer owner, ServerLevel level, Vec3 at, int count) {
        UUID id = owner.getUUID();
        long hi = id.getMostSignificantBits();
        long lo = id.getLeastSignificantBits();
        for (int i = 0; i < count; i++) {
            Util.run(level, "summon minecraft:wolf %f %f %f {Tags:[\"orbital_new\"],PersistenceRequired:1b,"
                            + "Owner:[I;%d,%d,%d,%d]}",
                    at.x, at.y + 0.5, at.z, (int) (hi >> 32), (int) hi, (int) (lo >> 32), (int) lo);
        }
        // amplifier 1 = level II
        for (String effect : new String[]{"strength", "speed", "resistance"}) {
            Util.run(level, "effect give @e[tag=orbital_new] minecraft:%s infinite 1", effect);
        }
        Util.run(level, "effect give @e[tag=orbital_new] minecraft:fire_resistance infinite 0");
        Util.run(level, "tag @e[tag=orbital_new] remove orbital_new");
    }

    public static void clear() {
        THORNS.clear();
    }
}
