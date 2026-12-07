package com.liuzhihang.doc.view.ui.settings;

import java.awt.*;
import java.util.EnumMap;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.swing.*;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter.Feature;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptor;
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.ui.Messages;
import com.liuzhihang.doc.view.constant.TranslationConstant;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;
import com.liuzhihang.doc.view.service.translator.TranslatorService;
import com.liuzhihang.doc.view.ui.inner.SupportView;
import org.apache.commons.io.FileUtils;

/**
 * @author wangchao
 * @date 2019/08/25
 */
public class CommonSettingsView {
    private static final Logger LOGGER = Logger.getInstance(CommonSettingsView.class);
    private TranslatorService translatorService = ApplicationManager.getApplication().getService(TranslatorService.class);
    private EasyDocConfig config = ApplicationManager.getApplication().getService(EasyDocConfigComponent.class).getState();

    private JPanel panel;
    private JComponent settingsTabs;
    private final DictionaryEditor dictionary;
    private JPanel commonPanel;
    private JComboBox<?> translatorBox;
    private JLabel translatorLabel;
    private JButton importButton;
    private JButton exportButton;
    private JTextField appIdTextField;
    private JTextField tokenTextField;
    private JButton resetButton;
    private JButton clearButton;
    private JLabel appIdLabel;
    private JLabel tokenLabel;
    private JTextField secretIdTextField;
    private JTextField secretKeyTextField;
    private JLabel secretIdLabel;
    private JLabel secretKeyLabel;
    private JButton starButton;
    private JButton payButton;
    private JTextField accessKeyIdTextField;
    private JTextField accessKeySecretTextField;
    private JLabel accessKeyIdLabel;
    private JLabel accessKeySecretLabel;
    private JButton reviewsButton;
    private JPanel supportPanel;
    private JTextField youdaoAppKeyTextField;
    private JTextField youdaoAppSecretTextField;
    private JLabel youdaoAppKeyLabel;
    private JLabel youdaoAppSecretLabel;
    private JTextField microsoftKeyTextField;
    private JTextField googleKeyTextField;
    private JLabel microsoftKeyLabel;
    private JLabel googleKeyLabel;
    private JTextField chatGlmApiKeyTextField;
    private JLabel chatGlmApiKeyLabel;
    private JTextField openAiApiKeyTextField;
    private JLabel openAiApiKeyLabel;
    private JTextField openAiApiUrlTextField;
    private JLabel openAiApiUrlLabel;
    private JTextField openAiModelTextField;
    private JLabel openAiModelLabel;

    private JTextField microsoftRegionTextField;
    private JLabel microsoftRegionLabel;
    private JTextField timeoutTextField;
    private JLabel timeoutLabel;
    private JTextField customUrlTextField;
    private JLabel customUrlLabel;
    private JButton customUrlHelpButton;
    private JComboBox<String> customHttpMethodBox;
    private JLabel customHttpMethodLabel;

    private record Controls(JLabel label, JTextField input) {}
    private final EnumMap<TranslationField, Controls> translationControls = new EnumMap<>(TranslationField.class);

    private static final String CUSTOM_HELP_URL
        = "https://github.com/starcwang/easy_javadoc/blob/master/doc/%E8%87%AA%E5%AE%9A%E4%B9%89%E6%8E%A5%E5%8F%A3%E8%AF%B4%E6%98%8E.md";

    private static final List<String> CREDENTIAL_FIELDS = List.of("appId", "token", "secretKey", "secretId",
        "accessKeyId", "accessKeySecret", "youdaoAppKey", "youdaoAppSecret", "googleKey", "chatGlmApiKey",
        "openAiApiKey", "microsoftKey");

    public CommonSettingsView() {
        dictionary = new DictionaryEditor(config);
        if (translatorBox != null) {
            bindTranslationFields();
            resetTranslation();
            setVisible(translatorBox.getSelectedItem());
        }

        if (importButton == null || exportButton == null || resetButton == null || clearButton == null
            || starButton == null || reviewsButton == null || payButton == null || translatorBox == null
            || customUrlHelpButton == null) {
            return;
        }

        importButton.addActionListener(event -> {
            FileChooserDescriptor descriptor = FileChooserDescriptorFactory.createSingleFileDescriptor("json");
            descriptor.setForcedToUseIdeaFileChooser(true);
            VirtualFile file = FileChooser.chooseFile(descriptor, null, null);
            if (file == null) {
                return;
            }
            if (!file.exists()) {
                LOGGER.error("file not exists:{}", file.getPath());
                return;
            }
            try {
                String json = FileUtils.readFileToString(new File(file.getPath()), StandardCharsets.UTF_8.name());
                JSONObject imported = JSON.parseObject(json);
                if (imported == null) {
                    throw new IllegalArgumentException("配置 JSON 为空");
                }
                JSONObject current = (JSONObject) JSON.toJSON(config);
                boolean sameModelEndpoint = java.util.Objects.equals(
                        imported.getString("openAiApiUrl"), current.getString("openAiApiUrl"));
                for (String field : CREDENTIAL_FIELDS) {
                    boolean canReuseCredential = !"openAiApiKey".equals(field) || sameModelEndpoint;
                    if (!imported.containsKey(field) && current.containsKey(field) && canReuseCredential) {
                        imported.put(field, current.get(field));
                    }
                }
                EasyDocConfig configuration = imported.toJavaObject(EasyDocConfig.class);
                configuration.migrateLegacyProjectMappings();
                var scripts = groovyTemplates(configuration);
                if (!scripts.isEmpty() && Messages.showYesNoDialog(
                        "导入的配置包含 Groovy 脚本。启用后，生成注释时脚本可在 IDE 进程中运行。",
                        "导入源码注释配置", "导入并启用脚本", "仅导入其他配置",
                        Messages.getWarningIcon()) != Messages.YES) {
                    scripts.forEach(template -> template.getCustomMap().values().removeIf(CommonSettingsView::isGroovy));
                }
                ApplicationManager.getApplication().getService(EasyDocConfigComponent.class).loadState(configuration);
                ApplicationManager.getApplication().getService(TranslatorService.class).clearCache();
                refresh();
            } catch (Exception e) {
                Messages.showErrorDialog("无法读取选中的配置，请检查文件格式。", "导入源码注释配置");
            }
        });

        exportButton.addActionListener(event -> {
            FileChooserDescriptor descriptor = FileChooserDescriptorFactory.createSingleFolderDescriptor();
            descriptor.setForcedToUseIdeaFileChooser(true);
            VirtualFile file = FileChooser.chooseFile(descriptor, null, null);
            if (file == null) {
                return;
            }
            if (!file.exists()) {
                LOGGER.error("folder not exists:{}", file.getPath());
                return;
            }
            try {
                File targetFile = new File(file.getPath(), "easy_javadoc.json");
                if (targetFile.exists() && Messages.showYesNoDialog(
                        "所选目录已存在 easy_javadoc.json。", "覆盖导出文件", Messages.getQuestionIcon()) != Messages.YES) {
                    return;
                }
                JSONObject exported = (JSONObject) JSON.toJSON(config);
                CREDENTIAL_FIELDS.forEach(exported::remove);
                dictionary.exportTo(exported);
                FileUtils.writeStringToFile(targetFile, JSON.toJSONString(exported, Feature.PrettyFormat), StandardCharsets.UTF_8);
            } catch (Exception e) {
                Messages.showErrorDialog("无法写入所选目录。", "导出源码注释配置");
            }
        });

        resetButton.addActionListener(event -> {
            int result = JOptionPane.showConfirmDialog(null, "重置将删除所有配置，确认重置?", "确认", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.INFORMATION_MESSAGE);
            if (result == JOptionPane.OK_OPTION) {
                config.reset();
                ApplicationManager.getApplication().getService(TranslatorService.class).clearCache();
                refresh();
            }
        });

        clearButton.addActionListener(event -> {
            int result = JOptionPane.showConfirmDialog(null, "确认清空缓存?", "确认", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.INFORMATION_MESSAGE);
            if (result == JOptionPane.OK_OPTION) {
                translatorService.clearCache();
            }
        });

        starButton.addActionListener(event -> {
            try {
                Desktop dp = Desktop.getDesktop();
                if (dp.isSupported(Desktop.Action.BROWSE)) {
                    dp.browse(URI.create("https://github.com/starcwang/easy_javadoc"));
                }
            } catch (Exception e) {
                LOGGER.error("open url failed:https://github.com/starcwang/easy_javadoc", e);
            }
        });

        reviewsButton.addActionListener(event -> {
            try {
                Desktop dp = Desktop.getDesktop();
                if (dp.isSupported(Desktop.Action.BROWSE)) {
                    dp.browse(URI.create("https://plugins.jetbrains.com/plugin/12977-easy-javadoc/reviews"));
                }
            } catch (Exception e) {
                LOGGER.error("open url failed:https://plugins.jetbrains.com/plugin/12977-easy-javadoc/reviews", e);
            }
        });

        payButton.addActionListener(event -> {
            SupportView supportView = new SupportView();
            supportView.show();
        });

        translatorBox.addItemListener(e -> {
            JComboBox<?> jComboBox = (JComboBox<?>)e.getSource();
            setVisible(jComboBox.getSelectedItem());
        });

        customUrlHelpButton.addActionListener(event -> {
            Desktop dp = Desktop.getDesktop();
            if (dp.isSupported(Desktop.Action.BROWSE)) {
                try {
                    dp.browse(URI.create(CUSTOM_HELP_URL));
                } catch (IOException e) {
                    LOGGER.error("open url failed: " + CUSTOM_HELP_URL, e);
                }
            }
        });

    }

    private void bindTranslationFields() {
        translationControls.put(TranslationField.APP_ID, new Controls(appIdLabel, appIdTextField));
        translationControls.put(TranslationField.TOKEN, new Controls(tokenLabel, tokenTextField));
        translationControls.put(TranslationField.SECRET_KEY, new Controls(secretKeyLabel, secretKeyTextField));
        translationControls.put(TranslationField.SECRET_ID, new Controls(secretIdLabel, secretIdTextField));
        translationControls.put(TranslationField.ACCESS_KEY_ID, new Controls(accessKeyIdLabel, accessKeyIdTextField));
        translationControls.put(TranslationField.ACCESS_KEY_SECRET, new Controls(accessKeySecretLabel, accessKeySecretTextField));
        translationControls.put(TranslationField.YOUDAO_APP_KEY, new Controls(youdaoAppKeyLabel, youdaoAppKeyTextField));
        translationControls.put(TranslationField.YOUDAO_APP_SECRET, new Controls(youdaoAppSecretLabel, youdaoAppSecretTextField));
        translationControls.put(TranslationField.MICROSOFT_KEY, new Controls(microsoftKeyLabel, microsoftKeyTextField));
        translationControls.put(TranslationField.MICROSOFT_REGION, new Controls(microsoftRegionLabel, microsoftRegionTextField));
        translationControls.put(TranslationField.GOOGLE_KEY, new Controls(googleKeyLabel, googleKeyTextField));
        translationControls.put(TranslationField.CHAT_GLM_API_KEY, new Controls(chatGlmApiKeyLabel, chatGlmApiKeyTextField));
        translationControls.put(TranslationField.OPEN_AI_API_URL, new Controls(openAiApiUrlLabel, openAiApiUrlTextField));
        translationControls.put(TranslationField.OPEN_AI_API_KEY, new Controls(openAiApiKeyLabel, openAiApiKeyTextField));
        translationControls.put(TranslationField.OPEN_AI_MODEL, new Controls(openAiModelLabel, openAiModelTextField));
        translationControls.put(TranslationField.CUSTOM_URL, new Controls(customUrlLabel, customUrlTextField));
    }

    private void setVisible(Object selectedItem) {
        translationControls.forEach((field, controls) -> {
            boolean visible = field.provider.equals(selectedItem);
            controls.label().setVisible(visible);
            controls.input().setVisible(visible);
        });
        boolean custom = TranslationConstant.CUSTOM_URL.equals(selectedItem);
        customUrlHelpButton.setVisible(custom);
        customHttpMethodBox.setVisible(custom);
        customHttpMethodLabel.setVisible(custom);
    }

    public void refresh() {
        dictionary.reset();
        resetTranslation();
    }

    private static List<EasyDocConfig.TemplateConfig> groovyTemplates(EasyDocConfig settings) {
        return java.util.stream.Stream.of(settings.getClassTemplateConfig(), settings.getMethodTemplateConfig(),
                settings.getFieldTemplateConfig(), settings.getKdocClassTemplateConfig(),
                settings.getKdocMethodTemplateConfig(), settings.getKdocFieldTemplateConfig())
            .filter(java.util.Objects::nonNull)
            .filter(template -> template.getCustomMap() != null
                && template.getCustomMap().values().stream().anyMatch(CommonSettingsView::isGroovy))
            .toList();
    }

    private static boolean isGroovy(EasyDocConfig.CustomValue value) {
        return value != null && value.getType() == EasyDocConfig.VariableType.GROOVY;
    }

    boolean isMappingsModified() {
        return dictionary.isModified();
    }

    void applyMappings() {
        dictionary.apply();
    }

    TranslationSettingsDraft translationDraft() {
        return new TranslationSettingsDraft((String) translatorBox.getSelectedItem(), timeoutTextField.getText(),
            (String) customHttpMethodBox.getSelectedItem(), field -> translationControls.get(field).input().getText());
    }

    void resetTranslation() {
        var draft = TranslationSettingsDraft.from(config);
        translatorBox.setSelectedItem(draft.translator());
        timeoutTextField.setText(draft.timeout());
        customHttpMethodBox.setSelectedItem(draft.httpMethod());
        translationControls.forEach((field, controls) -> controls.input().setText(draft.value(field)));
    }

    public JComponent getComponent() {
        if (settingsTabs == null) {
            var tabs = new com.intellij.ui.components.JBTabbedPane();
            tabs.addTab("模型与翻译", commonPanel);
            tabs.addTab("全局词典", dictionary.globalPanel);
            tabs.addTab("项目词典", dictionary.projectPanel);
            settingsTabs = tabs;
        }
        return settingsTabs;
    }

}
