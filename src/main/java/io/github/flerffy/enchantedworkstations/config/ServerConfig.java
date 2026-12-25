package io.github.flerffy.enchantedworkstations.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class ServerConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CONSERVATION_ENABLED;
    public static final ModConfigSpec.IntValue MAX_LEVEL;
    public static final ModConfigSpec.IntValue REFUND_PERCENT_PER_LEVEL;
    public static final ModConfigSpec.IntValue MAX_CRAFTS_PER_SHIFT_CLICK;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ELIGIBLE_RECIPES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("craftingTable.conservation");
        CONSERVATION_ENABLED = builder.define("enabled", true);
        MAX_LEVEL = builder.defineInRange("maxLevel", 5, 1, 5);
        REFUND_PERCENT_PER_LEVEL = builder.defineInRange("refundPercentPerLevel", 10, 0, 100);
        MAX_CRAFTS_PER_SHIFT_CLICK = builder
                .comment("Maximum eligible crafts per shift-click, including those with fully refunded inputs.")
                .defineInRange("maxCraftsPerShiftClick", 256, 1, 256);
        ELIGIBLE_RECIPES = builder
                .comment("Recipe IDs eligible for normal and shift-click refunds. Avoid reversible conversions.")
                .defineListAllowEmpty("eligibleRecipes", List.of(
                        "minecraft:stick", "minecraft:torch", "minecraft:crafting_table", "minecraft:chest",
                        "minecraft:furnace", "minecraft:wooden_pickaxe", "minecraft:bread", "minecraft:cake"),
                        () -> "minecraft:stick",
                        value -> value instanceof String id && id.contains(":") && ResourceLocation.tryParse(id) != null);
        builder.pop();
        SPEC = builder.build();
    }
}
