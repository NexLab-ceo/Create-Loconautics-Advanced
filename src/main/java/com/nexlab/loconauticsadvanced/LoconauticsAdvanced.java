package com.nexlab.loconauticsadvanced;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import com.nexlab.loconauticsadvanced.railway.integration.electricity.ElectricityIntegrationRegistry;
import com.nexlab.loconauticsadvanced.registry.LoconauticsAdvancedRegistries;

@Mod(LoconauticsAdvanced.MOD_ID)
public final class LoconauticsAdvanced {
    public static final String MOD_ID = "loconautics_advanced";

    public LoconauticsAdvanced(IEventBus modEventBus) {
        LoconauticsAdvancedRegistries.register(modEventBus);
        NeoForge.EVENT_BUS.register(InterlockingServerEvents.class);
        ElectricityIntegrationRegistry.logDetectedMods();
    }
}
