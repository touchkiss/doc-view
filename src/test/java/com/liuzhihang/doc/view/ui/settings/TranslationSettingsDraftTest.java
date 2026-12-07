package com.liuzhihang.doc.view.ui.settings;

import com.intellij.openapi.options.ConfigurationException;
import com.liuzhihang.doc.view.constant.TranslationConstant;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import junit.framework.TestCase;

public class TranslationSettingsDraftTest extends TestCase {
    public void testEveryProviderFieldRoundTripsWithItsOriginalValue() throws ConfigurationException {
        EasyDocConfig config = new EasyDocConfig();
        config.setCustomHttpMethod(null);
        assertFalse(TranslationSettingsDraft.from(config).isModified(config));
        var changed = new TranslationSettingsDraft(TranslationConstant.LOCAL_DICTIONARY, "1200", "POST",
            field -> "value-" + field.name());
        assertTrue(changed.isModified(config));
        changed.applyTo(config);
        assertFalse(changed.isModified(config));
        for (TranslationField field : TranslationField.values()) {
            assertEquals("value-" + field.name(), TranslationSettingsDraft.from(config).value(field));
        }
        assertEquals(1200, config.getTimeout());
        assertEquals("POST", config.getCustomHttpMethod());
    }

    public void testInvalidTimeoutPreservesPreviouslySavedSettings() {
        EasyDocConfig config = new EasyDocConfig();
        config.setToken("saved");
        var original = TranslationSettingsDraft.from(config);
        for (String timeout : new String[]{"", "0", "2147483648"}) {
            var invalid = new TranslationSettingsDraft(TranslationConstant.BAIDU_TRANSLATOR, timeout, "POST", field -> "edited");
            assertRejected(invalid, config);
            assertFalse(original.isModified(config));
        }
    }

    public void testModelValidationRequiresKeyForRemoteEndpoint() throws ConfigurationException {
        EasyDocConfig config = new EasyDocConfig();
        assertRejected(model("https://api.openai.com/v1", ""), config);
        assertRejected(model("http://127.0.0.1:11434/v1", "", ""), config);
        model("http://127.0.0.1:11434/v1", "").applyTo(config);
        assertEquals("", config.getOpenAiApiKey());
        model("https://api.openai.com/v1", "example-key").applyTo(config);
        assertEquals("example-key", config.getOpenAiApiKey());
    }

    public void testCustomUrlValidationAndWhitespaceNormalization() throws ConfigurationException {
        EasyDocConfig config = new EasyDocConfig();
        var missingQuery = new TranslationSettingsDraft(TranslationConstant.CUSTOM_URL, "10", "GET",
            field -> field == TranslationField.CUSTOM_URL ? "https://example.test/{from}/{to}" : "");
        assertRejected(missingQuery, config);
        String url = "https://example.test/{from}/{to}/{query}";
        new TranslationSettingsDraft(TranslationConstant.CUSTOM_URL, "10", "GET",
            field -> field == TranslationField.CUSTOM_URL ? " " + url + " " : "").applyTo(config);
        assertEquals(url, config.getCustomUrl());
    }

    private static TranslationSettingsDraft model(String url, String key) {
        return model(url, key, "sample-model");
    }

    private static TranslationSettingsDraft model(String url, String key, String model) {
        return new TranslationSettingsDraft(TranslationConstant.OPENAI_GPT, "20", "GET", field -> switch (field) {
            case OPEN_AI_API_URL -> url;
            case OPEN_AI_API_KEY -> key;
            case OPEN_AI_MODEL -> model;
            default -> "";
        });
    }

    private static void assertRejected(TranslationSettingsDraft draft, EasyDocConfig config) {
        try {
            draft.applyTo(config);
            fail("Expected invalid translation settings to be rejected");
        } catch (ConfigurationException expected) {
            assertFalse(expected.getMessage().isBlank());
        }
    }
}
