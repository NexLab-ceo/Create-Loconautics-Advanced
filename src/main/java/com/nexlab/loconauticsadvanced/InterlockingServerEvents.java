package com.nexlab.loconauticsadvanced;

import com.nexlab.loconauticsadvanced.railway.interlocking.InterlockingRuntime;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class InterlockingServerEvents {
    private InterlockingServerEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        InterlockingRuntime.serverTick(event.getServer());
    }
}
