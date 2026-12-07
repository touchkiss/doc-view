package com.liuzhihang.doc.view.ui.settings.template;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.options.ConfigurationException;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.util.ui.UIUtil;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.config.EasyDocConfig.TemplateConfig;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;
import com.liuzhihang.doc.view.ui.settings.javadoc.template.ClassSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.javadoc.template.FieldSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.javadoc.template.MethodSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.kdoc.template.KtClassSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.kdoc.template.KtFieldSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.kdoc.template.KtMethodSettingsConfigurable;

import javax.swing.JTextArea;

public class TemplateSettingsConfigurableTest extends BasePlatformTestCase {
    public void testEachPageReadsAndWritesItsOwnTemplate() throws ConfigurationException {
        EasyDocConfig config = ApplicationManager.getApplication().getService(EasyDocConfigComponent.class).getState();
        checkTemplate(new ClassSettingsConfigurable(), config.getClassTemplateConfig());
        checkTemplate(new MethodSettingsConfigurable(), config.getMethodTemplateConfig());
        checkTemplate(new FieldSettingsConfigurable(), config.getFieldTemplateConfig());
        checkTemplate(new KtClassSettingsConfigurable(), config.getKdocClassTemplateConfig());
        checkTemplate(new KtMethodSettingsConfigurable(), config.getKdocMethodTemplateConfig());
        checkTemplate(new KtFieldSettingsConfigurable(), config.getKdocFieldTemplateConfig());
    }

    private void checkTemplate(TemplateSettingsConfigurable page, TemplateConfig config) throws ConfigurationException {
        Boolean savedMode = config.getIsDefault();
        String savedText = config.getTemplate();
        var savedVariables = config.getCustomMap();
        String original = "/** " + page.getDisplayName() + " */";
        try {
            config.setIsDefault(false);
            config.setTemplate(original);
            assertFalse(page.isModified());
            JTextArea editor = UIUtil.findComponentOfType(page.createComponent(), JTextArea.class);
            assertNotNull(editor);
            assertTrue(editor.isEnabled());
            assertEquals(original, editor.getText());

            editor.setText("invalid");
            try {
                page.apply();
                fail("Invalid comment persisted");
            } catch (ConfigurationException expected) {
                assertEquals(original, config.getTemplate());
            }
            editor.setText("/** 更新 */");
            assertTrue(page.isModified());
            page.apply();
            assertEquals("/** 更新 */", config.getTemplate());
            assertFalse(page.isModified());

            config.setIsDefault(true);
            page.reset();
            assertFalse(editor.isEnabled());
            assertFalse(page.isModified());
        } finally {
            page.disposeUIResources();
            config.setIsDefault(savedMode);
            config.setTemplate(savedText);
            config.setCustomMap(savedVariables);
        }
    }
}
