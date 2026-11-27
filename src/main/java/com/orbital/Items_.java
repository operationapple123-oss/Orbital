package com.orbital;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Creating and reading orbital items. They are vanilla items with custom data. */
public final class Items_ {
    private static final String TYPE = "orbital_type";
    private static final String INFINITY = "orbital_infinity";

    private Items_() {}

    public static ItemStack create(OrbitalType type, boolean infinity) {
        ItemStack stack = new ItemStack(type.totem ? Items.TOTEM_OF_UNDYING : Items.FISHING_ROD);
        // The mod handles totem popping itself, so remove the vanilla behaviour.
        if (type.totem) stack.remove(DataComponents.DEATH_PROTECTION);
        apply(stack, type, infinity);
        return stack;
    }

    public static void apply(ItemStack stack, OrbitalType type, boolean infinity) {
        CompoundTag tag = tag(stack);
        tag.putString(TYPE, type.id());
        tag.putBoolean(INFINITY, infinity);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        rename(stack, type, infinity);
    }

    public static void setInfinity(ItemStack stack, boolean infinity) {
        OrbitalType type = type(stack);
        if (type != null) apply(stack, type, infinity);
    }

    public static void unlink(ItemStack stack) {
        CompoundTag tag = tag(stack);
        tag.remove(TYPE);
        tag.remove(INFINITY);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.remove(DataComponents.CUSTOM_NAME);
        stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
    }

    public static OrbitalType type(ItemStack stack) {
        if (stack.isEmpty()) return null;
        String id = tag(stack).getStringOr(TYPE, "");
        return id.isEmpty() ? null : OrbitalType.parse(id);
    }

    public static boolean infinite(ItemStack stack) {
        return tag(stack).getBooleanOr(INFINITY, false);
    }

    private static CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static void rename(ItemStack stack, OrbitalType type, boolean infinity) {
        String name = "Orbital " + type.display + (infinity ? " ∞" : "");
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }
}
