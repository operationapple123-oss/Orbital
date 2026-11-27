package com.orbital;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class OrbitalCommands {
    private OrbitalCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("orbital")
                .then(literal("give").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(argument("name", EntityArgument.players())
                                .then(argument("type", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(OrbitalType.ids(false), b))
                                        .executes(c -> give(c, false))
                                        .then(literal("infinity").executes(c -> give(c, true))))))
                .then(literal("link").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(argument("type", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(OrbitalType.ids(true), b))
                                .executes(c -> link(c, false))
                                .then(literal("infinity").executes(c -> link(c, true)))))
                .then(literal("unlink").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(OrbitalCommands::unlink))
                .then(literal("infinity").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(argument("value", BoolArgumentType.bool()).executes(OrbitalCommands::infinity)))
                .then(literal("station")
                        .then(literal("set").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(argument("station", StringArgumentType.word()).executes(OrbitalCommands::stationSet)))
                        .then(literal("delete").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(argument("station", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(OrbitalMod.data.stations.keySet(), b))
                                        .executes(OrbitalCommands::stationDelete)))
                        .then(literal("use")
                                .then(argument("station", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(OrbitalMod.data.stations.keySet(), b))
                                        .executes(OrbitalCommands::stationUse)))
                        .then(literal("list").executes(c -> reply(c, "Stations: "
                                + (OrbitalMod.data.stations.isEmpty() ? "none" : String.join(", ", OrbitalMod.data.stations.keySet())))))));

        dispatcher.register(literal("oconfig").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(OrbitalCommands::show)
                .then(literal("set")
                        .then(argument("key", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(keys(), b))
                                .then(argument("value", StringArgumentType.word()).executes(OrbitalCommands::set))))
                .then(literal("reload").executes(c -> {
                    OrbitalMod.data = OrbitalData.load();
                    return reply(c, "Config reloaded.");
                }))
                .then(literal("immortality")
                        .then(literal("list").executes(OrbitalCommands::immortalList))
                        .then(argument("name", EntityArgument.players())
                                .executes(c -> immortal(c, null))
                                .then(argument("value", BoolArgumentType.bool())
                                        .executes(c -> immortal(c, BoolArgumentType.getBool(c, "value")))))));
    }

    private static int reply(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal("[Orbital] " + text), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal("[Orbital] " + text));
        return 0;
    }

    private static int give(CommandContext<CommandSourceStack> c, boolean infinity) throws CommandSyntaxException {
        OrbitalType type = OrbitalType.parse(StringArgumentType.getString(c, "type"));
        if (type == null) return fail(c, "Unknown type. Types: " + String.join(", ", OrbitalType.ids(false)));
        int count = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(c, "name")) {
            ItemStack stack = Items_.create(type, infinity);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
            count++;
        }
        return reply(c, "Gave " + type.display + (infinity ? " (infinity)" : "") + " to " + count + " player(s).");
    }

    private static int link(CommandContext<CommandSourceStack> c, boolean infinity) throws CommandSyntaxException {
        OrbitalType type = OrbitalType.parse(StringArgumentType.getString(c, "type"));
        if (type == null || type.totem) return fail(c, "Rod types: " + String.join(", ", OrbitalType.ids(true)));
        ItemStack held = c.getSource().getPlayerOrException().getMainHandItem();
        if (!held.is(Items.FISHING_ROD)) return fail(c, "Hold a fishing rod in your main hand.");
        Items_.apply(held, type, infinity);
        return reply(c, "Linked " + type.display + " to your rod.");
    }

    private static int unlink(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ItemStack held = c.getSource().getPlayerOrException().getMainHandItem();
        OrbitalType type = Items_.type(held);
        if (type == null || type.totem) return fail(c, "Hold a linked rod in your main hand.");
        Items_.unlink(held);
        return reply(c, "Rod is normal again.");
    }

    private static int infinity(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ItemStack held = c.getSource().getPlayerOrException().getMainHandItem();
        if (Items_.type(held) == null) return fail(c, "Hold an orbital item in your main hand.");
        boolean value = BoolArgumentType.getBool(c, "value");
        Items_.setInfinity(held, value);
        return reply(c, "Infinity " + (value ? "on." : "off."));
    }

    private static int stationSet(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "station");
        OrbitalMod.data.stations.put(name, new OrbitalData.Loc(
                Util.dimension((ServerLevel) p.level()), p.getX(), p.getY(), p.getZ()));
        OrbitalMod.data.save();
        return reply(c, "Station '" + name + "' saved here.");
    }

    private static int stationDelete(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "station");
        if (OrbitalMod.data.stations.remove(name) == null) return fail(c, "No station called " + name);
        OrbitalMod.data.save();
        return reply(c, "Deleted station " + name);
    }

    private static int stationUse(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "station");
        OrbitalData.Loc loc = OrbitalMod.data.stations.get(name);
        if (loc == null) return fail(c, "No station called " + name);
        OrbitalMod.data.destinations.put(p.getStringUUID(), loc);
        OrbitalMod.data.save();
        return reply(c, "Your Stasis Totem now takes you to " + name);
    }

    private static List<String> keys() {
        List<String> keys = new ArrayList<>(OrbitalMod.data.flags.keySet());
        keys.addAll(OrbitalMod.data.numbers.keySet());
        return keys;
    }

    private static int show(CommandContext<CommandSourceStack> c) {
        StringBuilder out = new StringBuilder("Settings (/oconfig set <key> <value>):");
        OrbitalMod.data.flags.forEach((k, v) -> out.append("\n ").append(k).append(" = ").append(v));
        OrbitalMod.data.numbers.forEach((k, v) -> out.append("\n ").append(k).append(" = ").append(v));
        return reply(c, out.toString());
    }

    private static int set(CommandContext<CommandSourceStack> c) {
        String key = StringArgumentType.getString(c, "key");
        String value = StringArgumentType.getString(c, "value");
        OrbitalData data = OrbitalMod.data;
        if (data.flags.containsKey(key)) {
            if (!value.equals("true") && !value.equals("false")) return fail(c, key + " must be true or false.");
            data.flags.put(key, value.equals("true"));
        } else if (data.numbers.containsKey(key)) {
            int number;
            try {
                number = Integer.parseInt(value);
            } catch (NumberFormatException e) {
                return fail(c, key + " must be a whole number.");
            }
            int max = OrbitalData.maxFor(key);
            if (number < 0 || number > max) return fail(c, key + " must be 0 to " + max + ".");
            data.numbers.put(key, number);
        } else {
            return fail(c, "Unknown setting " + key);
        }
        data.save();
        return reply(c, key + " = " + value);
    }

    /** value == null toggles */
    private static int immortal(CommandContext<CommandSourceStack> c, Boolean value) throws CommandSyntaxException {
        for (ServerPlayer p : EntityArgument.getPlayers(c, "name")) {
            String id = p.getStringUUID();
            boolean on = value != null ? value : !OrbitalMod.data.immortalPlayers.contains(id);
            if (on) OrbitalMod.data.immortalPlayers.add(id);
            else OrbitalMod.data.immortalPlayers.remove(id);
            reply(c, p.getScoreboardName() + " immortality " + (on ? "ON" : "OFF"));
            Util.tell(p, "Immortality " + (on ? "ON" : "OFF"));
        }
        OrbitalMod.data.save();
        if (!OrbitalMod.data.flag("immortality")) {
            reply(c, "Note: immortality is switched off globally (/oconfig set immortality true).");
        }
        return 1;
    }

    private static int immortalList(CommandContext<CommandSourceStack> c) {
        List<String> names = new ArrayList<>();
        for (String id : OrbitalMod.data.immortalPlayers) {
            ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayer(java.util.UUID.fromString(id));
            names.add(p != null ? p.getScoreboardName() : id + " (offline)");
        }
        return reply(c, "Immortal players: " + (names.isEmpty() ? "none" : String.join(", ", names)));
    }
}
