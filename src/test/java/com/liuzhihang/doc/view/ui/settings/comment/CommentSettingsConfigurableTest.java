package com.liuzhihang.doc.view.ui.settings.comment;

import com.intellij.openapi.options.ConfigurationException;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.util.ui.UIUtil;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;
import com.liuzhihang.doc.view.ui.settings.javadoc.JavadocSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.kdoc.KdocSettingsConfigurable;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JTextField;

public class CommentSettingsConfigurableTest extends BasePlatformTestCase {
    public void testJavaAndKotlinDraftsValidateBeforeWritingTheirOwnSettings() throws ConfigurationException {
        EasyDocConfig settings = EasyDocConfigComponent.currentSettings();
        String javaAuthor = settings.getAuthor();
        String kotlinAuthor = settings.getKdocAuthor();
        String returnType = settings.getMethodReturnType();
        String paramType = settings.getKdocParamType();
        var java = new JavadocSettingsConfigurable();
        var kotlin = new KdocSettingsConfigurable();
        try {
            settings.setAuthor("Original Java");
            settings.setKdocAuthor("Original Kotlin");
            settings.setMethodReturnType(EasyDocConfig.LINK_RETURN_TYPE);
            settings.setKdocParamType(EasyDocConfig.LINK_PARAM_TYPE);
            assertFalse(java.isModified());
            assertFalse(kotlin.isModified());
            JComponent javaPanel = java.createComponent();
            JComponent kotlinPanel = kotlin.createComponent();
            assertFalse(java.isModified());
            assertFalse(kotlin.isModified());

            for (var page : new CommentSettingsConfigurable[]{java, kotlin}) {
                boolean isJava = page == java;
                JComponent panel = isJava ? javaPanel : kotlinPanel;
                JTextField author = field(panel, isJava ? "Original Java" : "Original Kotlin");
                String format = isJava ? settings.getDateFormat() : settings.getKdocDateFormat();
                JTextField date = field(panel, format);
                author.setText("Edited");
                date.setText("yyyy-MM-dd XXX"); // LocalDateTime has no offset.
                assertTrue(page.isModified());
                try {
                    page.apply();
                    fail("Unsupported date pattern was saved");
                } catch (ConfigurationException expected) {
                    assertEquals(isJava ? "Original Java" : "Original Kotlin",
                            isJava ? settings.getAuthor() : settings.getKdocAuthor());
                    assertEquals(format, isJava ? settings.getDateFormat() : settings.getKdocDateFormat());
                }
                page.reset();
                assertFalse(page.isModified());
                assertEquals(format, date.getText());
            }

            field(javaPanel, "Original Java").setText("Java edited");
            select(javaPanel, "link模式", "code模式");
            java.apply();
            assertEquals("Java edited", settings.getAuthor());
            assertEquals(EasyDocConfig.CODE_RETURN_TYPE, settings.getMethodReturnType());
            assertEquals("Original Kotlin", settings.getKdocAuthor());
            assertEquals(EasyDocConfig.LINK_PARAM_TYPE, settings.getKdocParamType());

            field(kotlinPanel, "Original Kotlin").setText("Kotlin edited");
            select(kotlinPanel, EasyDocConfig.LINK_PARAM_TYPE, EasyDocConfig.NORMAL_PARAM_TYPE);
            kotlin.apply();
            assertEquals("Kotlin edited", settings.getKdocAuthor());
            assertEquals(EasyDocConfig.NORMAL_PARAM_TYPE, settings.getKdocParamType());
            assertEquals(EasyDocConfig.CODE_RETURN_TYPE, settings.getMethodReturnType());
            assertEquals("Java edited", settings.getAuthor());
            java.disposeUIResources();
            assertEquals("Java edited", field(java.createComponent(), "Java edited").getText());
            assertFalse(kotlin.isModified());
        } finally {
            java.disposeUIResources();
            kotlin.disposeUIResources();
            settings.setAuthor(javaAuthor);
            settings.setKdocAuthor(kotlinAuthor);
            settings.setMethodReturnType(returnType);
            settings.setKdocParamType(paramType);
        }
    }

    private static JTextField field(JComponent panel, String value) {
        for (JTextField field : UIUtil.uiTraverser(panel).filter(JTextField.class)) {
            if (value.equals(field.getText())) {
                return field;
            }
        }
        throw new AssertionError("Missing field with value " + value);
    }

    private static void select(JComponent panel, String original, String value) {
        for (JComboBox<?> box : UIUtil.uiTraverser(panel).filter(JComboBox.class)) {
            if (original.equals(box.getSelectedItem())) {
                box.setSelectedItem(value);
                assertEquals(value, box.getSelectedItem());
                return;
            }
        }
        fail("Missing choice " + original);
    }
}
