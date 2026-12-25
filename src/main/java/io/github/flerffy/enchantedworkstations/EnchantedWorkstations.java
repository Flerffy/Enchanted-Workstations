package io.github.flerffy.enchantedworkstations;

import io.github.flerffy.enchantedworkstations.config.ServerConfig;
import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

import javax.annotation.Nonnull;

@Mod(EnchantedWorkstations.MOD_ID)
public final class EnchantedWorkstations {
    public static final String MOD_ID = "enchantedworkstations";

    public EnchantedWorkstations(@Nonnull IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        TableEnchantments.register(modBus);
    }
}
