package com.nexlab.loconauticsadvanced.railway.electric;

import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/** Server-authoritative evaluator for the persisted railway electrical topology. */
public final class RailwayElectricalRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("Loconautics Advanced/Electrification");
    private static final long EVALUATION_INTERVAL_TICKS = 5;
    private static final ElectricPowerNetwork NETWORK = new ElectricPowerNetwork();

    private static volatile ElectrifiedRouteGuard.PowerSnapshot latestSnapshot;

    private RailwayElectricalRuntime() {
    }

    public static Optional<ElectrifiedRouteGuard.PowerSnapshot> latestSnapshot() {
        return Optional.ofNullable(latestSnapshot);
    }

    public static void serverTick(MinecraftServer server) {
        long tick = server.overworld().getGameTime();
        if (tick % EVALUATION_INTERVAL_TICKS != 0) {
            return;
        }

        try {
            RailwayElectricalSavedData data = RailwayElectricalSavedData.get(server);
            ElectricPowerNetwork.Snapshot snapshot = data.evaluate(NETWORK, java.util.List.of());
            latestSnapshot = new ElectrifiedRouteGuard.PowerSnapshot(snapshot, tick);
        } catch (RuntimeException exception) {
            // Keep the previous timestamp. Consumers will fail closed when it ages out.
            LOGGER.error("Could not evaluate railway electrical network; retaining last snapshot", exception);
        }
    }
}
