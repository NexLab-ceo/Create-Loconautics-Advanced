package com.nexlab.loconauticsadvanced.railway.integration.electricity;

import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Detects optional electricity mods without linking against their classes.
 * This keeps Loconautics Advanced loadable when none of them is installed.
 */
public final class ElectricityIntegrationRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("Loconautics Advanced/Electricity");
    private static final List<Integration> INTEGRATIONS = List.of(
            new Integration("powergrid", "Create: Power Grid", Role.CIRCUIT_SIMULATION),
            new Integration("create_new_age", "Create: New Age", Role.GENERATION_AND_STORAGE),
            new Integration("electroenergetics", "Create: Electro Energetics", Role.RAILWAY_ELECTRIFICATION)
    );

    private ElectricityIntegrationRegistry() {
    }

    public static List<IntegrationStatus> detectInstalled() {
        return INTEGRATIONS.stream()
                .map(integration -> new IntegrationStatus(
                        integration.modId(),
                        integration.displayName(),
                        integration.role(),
                        ModList.get().isLoaded(integration.modId())
                ))
                .toList();
    }

    public static void logDetectedMods() {
        List<IntegrationStatus> installed = detectInstalled();
        long count = installed.stream().filter(IntegrationStatus::installed).count();
        LOGGER.info("Detected {}/{} optional electricity integrations", count, installed.size());
        for (IntegrationStatus status : installed) {
            LOGGER.info("{}: {}", status.displayName(), status.installed() ? "detected" : "not installed");
        }
    }

    public enum Role {
        CIRCUIT_SIMULATION,
        GENERATION_AND_STORAGE,
        RAILWAY_ELECTRIFICATION
    }

    public record Integration(String modId, String displayName, Role role) {
    }

    public record IntegrationStatus(String modId, String displayName, Role role, boolean installed) {
    }
}
