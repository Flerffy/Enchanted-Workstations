package io.github.flerffy.enchantedworkstations;

import io.github.flerffy.enchantedworkstations.data.TableEnchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(EnchantedWorkstations.MOD_ID)
public final class EnchantedWorkstations {
    public static final String MOD_ID = "enchantedworkstations";

    public EnchantedWorkstations(IEventBus modBus) {
        TableEnchantments.register(modBus);
    }
}
