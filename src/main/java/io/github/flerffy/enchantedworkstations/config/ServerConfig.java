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
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_RECIPES;

    public static final ModConfigSpec.BooleanValue MEASURED_ENABLED;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> MEASURED_RECIPES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> MEASURED_EXCLUSIONS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("craftingTable");
        builder.push("conservation");
        CONSERVATION_ENABLED = builder.define("enabled", true);
        MAX_LEVEL = builder.defineInRange("maxLevel", 5, 1, 5);
        REFUND_PERCENT_PER_LEVEL = builder.defineInRange("refundPercentPerLevel", 10, 0, 100);
        MAX_CRAFTS_PER_SHIFT_CLICK = builder
                .comment("Maximum eligible crafts per shift-click, including those with fully refunded inputs.")
                .defineInRange("maxCraftsPerShiftClick", 256, 1, 256);
        ELIGIBLE_RECIPES = builder
                .comment("Use * for automatic selection of non-cyclic shaped and shapeless recipes.",
                        "Add recipe IDs to override automatic exclusions, or omit * to allow only listed IDs.",
                        "The original eight-recipe default list also enables automatic selection.")
                .defineListAllowEmpty("eligibleRecipes", List.of("*"), () -> "minecraft:stick",
                        value -> "*".equals(value) || isRecipeId(value));
        EXCLUDED_RECIPES = builder
                .comment("Recipe IDs that never receive refunds. These take precedence over eligibleRecipes.")
                .defineListAllowEmpty("excludedRecipes", List.<String>of(), () -> "minecraft:iron_block",
                        ServerConfig::isRecipeId);
        builder.pop();

        builder.push("measured");
        MEASURED_ENABLED = builder.define("enabled", true);
        MEASURED_RECIPES = builder
                .comment("Use * for non-cyclic shaped and shapeless recipes. Add IDs to allow exceptions.",
                        "Omit * to double only the listed recipes. Unstackable items are never doubled.")
                .defineListAllowEmpty("eligibleRecipes", List.of("*"), () -> "minecraft:stick",
                        value -> "*".equals(value) || isRecipeId(value));
        MEASURED_EXCLUSIONS = builder
                .comment("Recipe IDs that never receive doubled output. These take precedence over eligibleRecipes.")
                .defineListAllowEmpty("excludedRecipes", List.<String>of(), () -> "minecraft:iron_block",
                        ServerConfig::isRecipeId);
        builder.pop(2);
        SPEC = builder.build();
    }

    private static boolean isRecipeId(Object value) {
        return value instanceof String id && id.indexOf(':') > 0 && !id.endsWith(":")
                && ResourceLocation.tryParse(id) != null;
    }
}
