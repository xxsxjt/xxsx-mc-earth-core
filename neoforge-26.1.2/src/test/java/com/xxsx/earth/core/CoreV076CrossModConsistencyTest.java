package com.xxsx.earth.core;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class CoreV076CrossModConsistencyTest {
    private static Map<String, String> loadLang(String resource) throws IOException {
        try (InputStream in = CoreV076CrossModConsistencyTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, "Missing lang resource: " + resource);
            Type type = new TypeToken<Map<String, String>>() {}.getType();
            return new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), type);
        }
    }

    @Test
    void spiritQiSoluteTranslationMatchesXuanxueCanonicalWording() throws IOException {
        Map<String, String> en = loadLang("/assets/earth_core/lang/en_us.json");
        Map<String, String> zh = loadLang("/assets/earth_core/lang/zh_cn.json");
        assertEquals("Spirit Qi Essence", en.get("solute.earth_xuanxue.spirit_qi"));
        assertEquals("灵气精粹", zh.get("solute.earth_xuanxue.spirit_qi"));
    }
}
