package com.xxsx.earth.core;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.xxsx.earth.core.api.v1.FluidMixtureApi;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

final class CoreV075QualityPassTest {
    private static final Pattern MC_FORMAT_PATTERN = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");

    private static Map<String, String> loadLang(String resource) throws IOException {
        try (InputStream in = CoreV075QualityPassTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, "Missing lang resource: " + resource);
            Type type = new TypeToken<Map<String, String>>() {}.getType();
            return new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), type);
        }
    }

    private static int countPlaceholdersAndAssertValid(String locale, String key, String value) {
        Matcher m = MC_FORMAT_PATTERN.matcher(value);
        int seq = 0;
        int maxIdx = 0;
        while (m.find()) {
            String argNum = m.group(1);
            String conv = m.group(2);
            if ("%".equals(conv)) {
                continue;
            }
            assertEquals("s", conv, locale + " key " + key + " has invalid Minecraft format specifier: " + m.group(0));
            if (argNum != null) {
                maxIdx = Math.max(maxIdx, Integer.parseInt(argNum));
            } else {
                seq++;
                maxIdx = Math.max(maxIdx, seq);
            }
        }
        return maxIdx;
    }

    @Test
    void allLangTemplatesValidForMinecraftTranslatableContents() throws IOException {
        Map<String, String> en = loadLang("/assets/earth_core/lang/en_us.json");
        Map<String, String> zh = loadLang("/assets/earth_core/lang/zh_cn.json");
        assertEquals(en.keySet(), zh.keySet(), "en_us and zh_cn must have identical key sets");
        for (Map.Entry<String, String> e : en.entrySet()) {
            int enArgs = countPlaceholdersAndAssertValid("en_us", e.getKey(), e.getValue());
            int zhArgs = countPlaceholdersAndAssertValid("zh_cn", e.getKey(), zh.get(e.getKey()));
            assertEquals(enArgs, zhArgs, "Placeholder count mismatch between en_us and zh_cn for key " + e.getKey());
        }
    }

    @Test
    void pureSolventTooltipUsesLocalizedSoluteDisplayName() throws IOException {
        String src = Files.readString(Path.of("src/main/java/com/xxsx/earth/core/api/v1/FluidMixtureApi.java"), StandardCharsets.UTF_8);
        assertTrue(src.contains("Component.translatable(\"tooltip.earth_core.solution_pure\", soluteDisplayName(c.solventId()))"),
                "Pure solvent tooltip must localize solvent ID via soluteDisplayName");
        Component name = FluidMixtureApi.soluteDisplayName("earth_core:water");
        assertInstanceOf(TranslatableContents.class, name.getContents());
        assertEquals("solute.earth_core.water", ((TranslatableContents) name.getContents()).getKey());
    }

    @Test
    void forgingHooksOnlyUseActionbarAndAlignedStrikeCleanArgs() throws IOException {
        String src = Files.readString(Path.of("src/main/java/com/xxsx/earth/core/forging/WorldForgingHooks.java"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("sendSystemMessage\\s*\\(([^;]+)\\);").matcher(src);
        int count = 0;
        while (m.find()) {
            count++;
            assertTrue(m.group(1).trim().endsWith(", true"),
                    "Expected actionbar overlay (, true) on sendSystemMessage: " + m.group(1));
        }
        assertTrue(count >= 10, "Expected >=10 actionbar feedback calls in WorldForgingHooks");
        assertFalse(src.contains("strike.nextState().tipStrikes(),\n                                    strike.nextState().temperatureK()"),
                "msg.earth_core.forge.strike_clean has 4 %s placeholders and should pass 4 args");
    }
}
