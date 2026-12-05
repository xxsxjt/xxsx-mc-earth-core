package com.xxsx.earth.core;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Stage6ThinCoreForgingSpiTest {

    @Test
    void coreRetainsPureForgingSpiWithoutHijackingVanillaAnvilInteractions() throws Exception {
        assertNotNull(EarthCoreApi.forgingCraft());
        assertNotNull(EarthCoreApi.forging());
        assertEquals("0.7.4", EarthCore.VERSION);

        String earthCoreSrc = Files.readString(
                Path.of("src/main/java/com/xxsx/earth/core/EarthCore.java"),
                StandardCharsets.UTF_8
        );
        assertFalse(earthCoreSrc.contains("addListener(WorldForgingHooks::onRightClickBlock)"),
                "earth_core must not hijack vanilla anvil/campfire interactions; earth_forging owns active forging gameplay");
        assertFalse(earthCoreSrc.contains("addListener(WorldForgingHooks::onRightClickItemQuench)"),
                "earth_core must not hijack world fluid quench clicks; earth_forging owns active forging gameplay");
    }
}
