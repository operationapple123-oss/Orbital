package com.orbital;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class OrbitalMod implements ModInitializer {
    public static OrbitalData data;

    @Override
    public void onInitialize() {
        data = OrbitalData.load();

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                OrbitalCommands.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(server -> Util.tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Util.clear();
            Strikes.clear();
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Totems::onDamage);
        ServerLivingEntityEvents.ALLOW_DEATH.register(Totems::onDeath);

        // First use casts the line as normal. Using the rod again (reeling in) fires it.
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!(player instanceof ServerPlayer caster) || caster.isSpectator()) return InteractionResult.PASS;
            ItemStack rod = caster.getItemInHand(hand);
            OrbitalType type = Items_.type(rod);
            if (type == null || type.totem || caster.fishing == null) return InteractionResult.PASS;

            ServerLevel level = (ServerLevel) caster.level();
            Vec3 at = caster.fishing.position();
            Entity hooked = caster.fishing.getHookedIn();
            caster.fishing.discard();
            caster.fishing = null;

            if (!Items_.infinite(rod) && !data.flag("infinityAll")) {
                rod.shrink(1);
                Util.run(level, "execute at %s run playsound minecraft:entity.item.break player @a ~ ~ ~",
                        caster.getStringUUID());
            }
            Util.later(1, () -> Strikes.fire(type, caster, level, at, hooked));
            return InteractionResult.SUCCESS;
        });
    }
}
