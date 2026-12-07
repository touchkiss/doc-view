package com.liuzhihang.doc.view.ui.settings;

import com.intellij.openapi.options.ConfigurationException;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.ui.IdeBorderFactory;
import com.intellij.ui.components.JBPasswordField;
import com.intellij.ui.components.JBTextField;
import com.liuzhihang.doc.view.DocViewBundle;
import com.liuzhihang.doc.view.config.YApiSettings;
import com.liuzhihang.doc.view.config.YApiProfiles;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;


/**
 * YApi integration settings.
 */
public class YApiSettingForm {
    private static final String INVALID_PROJECT_ID = "notify.yapi.project.id";
    private static final String PROJECT_ID_PATTERN = "\\d+";
    private JPanel rootPanel;
    private JPanel yapiProjectPanel;
    private JLabel urlLabel;
    private JLabel projectIdLabel;
    private JLabel tokenLabel;
    private JBTextField urlTextField;
    private JBTextField projectIdTextField;
    private JBPasswordField tokenTextField;
    private JLabel credentialStorageHint;
    private JPanel integrationHelpContainer;

    private final Project project;
    private final JPanel page = new JPanel(new BorderLayout());
    private final JComboBox<Object> defaultProfile = new JComboBox<>();
    private final JButton edit = new JButton("编辑");
    private final JButton remove = new JButton("移除");
    private List<YApiProfiles.Entry> savedProfiles = List.of();
    private final List<YApiProfiles.Entry> drafts = new ArrayList<>();
    private static final String LOCAL = "仅使用当前工程配置";
    private static final String MISSING = "所选共享 Token 已移除";

    public YApiSettingForm(Project project) {
        this.project = project;
        urlLabel.setText(DocViewBundle.message("yapi.url"));
        projectIdLabel.setText(DocViewBundle.message("yapi.project.id"));
        tokenLabel.setText(DocViewBundle.message("yapi.token"));
        tokenLabel.setLabelFor(tokenTextField);
        credentialStorageHint.setText(DocViewBundle.message("integration.credentials.project.config"));
        integrationHelpContainer.setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        integrationHelpContainer.add(SettingsGuideHelp.create(project, "integrationHelpIcon",
                "integration.help.description", "integration.help.open", "/docs/user-guide/integrations.md"));
        yapiProjectPanel.setBorder(IdeBorderFactory.createTitledBorder(DocViewBundle.message("yapi.project.panel")));
        JPanel selector = new JPanel(new BorderLayout(8, 0));
        selector.add(new JLabel("当前工程使用的 Token"), BorderLayout.WEST);
        selector.add(defaultProfile, BorderLayout.CENTER);
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEADING));
        JButton add = new JButton("添加共享 Token");
        toolbar.add(add);
        toolbar.add(edit);
        toolbar.add(remove);
        selector.add(toolbar, BorderLayout.SOUTH);
        page.add(selector, BorderLayout.NORTH);
        page.add(rootPanel, BorderLayout.CENTER);
        defaultProfile.addActionListener(event -> updateEditor());
        add.addActionListener(event -> editProfile(null));
        edit.addActionListener(event -> editProfile((YApiProfiles.Entry) defaultProfile.getSelectedItem()));
        remove.addActionListener(event -> removeProfile());
        reset();
        tokenTextField.setToolTipText(DocViewBundle.message("integration.credentials.project.config"));
    }

    public JPanel getRootPanel() {
        return page;
    }

    private void editProfile(YApiProfiles.Entry selected) {
        var initial = selected;
        if (initial == null) {
            initial = new YApiProfiles.Entry();
            if (LOCAL.equals(defaultProfile.getSelectedItem())) {
                initial.setUrl(urlTextField.getText());
                initial.setToken(secret());
                try {
                    Long projectId = parseProjectId(projectIdTextField.getText());
                    initial.setProjectId(projectId == null ? 0 : projectId);
                } catch (ConfigurationException ignored) {
                    // The shared profile dialog validates the project ID before saving.
                }
            }
        }
        var dialog = new YApiProfileDialog(project, initial, drafts);
        if (dialog.showAndGet()) {
            var changed = dialog.entry();
            if (selected == null) {
                drafts.add(changed);
            } else {
                drafts.set(drafts.indexOf(selected), changed);
            }
            refreshProfiles(changed.getId());
        }
    }

    private void removeProfile() {
        if (Messages.showYesNoDialog(project, "移除后，使用此共享 Token 的其他工程也需要重新选择。", "移除共享 Token",
                Messages.getQuestionIcon()) == Messages.YES) {
            drafts.remove(defaultProfile.getSelectedItem());
            refreshProfiles(null);
        }
    }

    private void refreshProfiles(String selectedId) {
        defaultProfile.removeAllItems();
        defaultProfile.addItem(LOCAL);
        drafts.forEach(defaultProfile::addItem);
        if (selectedId != null) {
            drafts.stream().filter(entry -> selectedId.equals(entry.getId())).findFirst().ifPresentOrElse(
                    defaultProfile::setSelectedItem, () -> {
                        defaultProfile.addItem(MISSING);
                        defaultProfile.setSelectedItem(MISSING);
                    });
        }
        updateEditor();
    }

    private void updateEditor() {
        boolean shared = defaultProfile.getSelectedItem() instanceof YApiProfiles.Entry;
        edit.setEnabled(shared);
        remove.setEnabled(shared);
        yapiProjectPanel.setVisible(LOCAL.equals(defaultProfile.getSelectedItem()));
    }

    private String selectedId() {
        if (defaultProfile.getSelectedItem() instanceof YApiProfiles.Entry entry) {
            return entry.getId();
        }
        return MISSING.equals(defaultProfile.getSelectedItem()) ? YApiSettings.getInstance(project).getProfileId() : null;
    }

    public boolean isModified() {
        YApiSettings settings = YApiSettings.getInstance(project);
        if (!savedProfiles.equals(drafts) || !Objects.equals(selectedId(), settings.getProfileId())) {
            return true;
        }
        if (selectedId() != null) {
            return false;
        }
        String projectId = IntegrationSettingValues.trimmedOrEmpty(projectIdTextField.getText());
        String savedProjectId = settings.getProjectId() == null ? "" : settings.getProjectId().toString();
        return !IntegrationSettingValues.normalizedUrl(urlTextField.getText())
                .equals(IntegrationSettingValues.normalizedUrl(settings.getUrl()))
                || !projectId.equals(savedProjectId)
                || !secret().equals(IntegrationSettingValues.nullToEmpty(settings.getToken()));
    }

    public void apply() throws ConfigurationException {
        String id = selectedId();
        String url = id == null ? IntegrationSettingValues.normalizedUrl(urlTextField.getText()) : "";
        Long projectId = id == null ? parseProjectId(projectIdTextField.getText()) : null;
        String token = id == null ? secret() : "";
        var registry = YApiProfiles.getInstance();
        if (!savedProfiles.equals(drafts) && !registry.replace(savedProfiles, drafts)) {
            throw new ConfigurationException("共享 Token 列表已在其他窗口更新，请重置后再编辑");
        }
        if (id != null && registry.snapshot().stream().noneMatch(entry -> id.equals(entry.getId()))) {
            throw new ConfigurationException("所选共享 Token 已移除，请重新选择");
        }
        savedProfiles = List.copyOf(drafts);

        YApiSettings settings = new YApiSettings();
        settings.setProfileId(id);
        settings.setUrl(url);
        settings.setToken(token);
        settings.setProjectId(projectId);
        YApiSettings.getInstance(project).loadState(settings);
        tokenTextField.setText(token);
        urlTextField.setText(url);
        projectIdTextField.setText(projectId == null ? "" : projectId.toString());
    }

    private static Long parseProjectId(String rawProjectId) throws ConfigurationException {
        String projectId = IntegrationSettingValues.trimmedOrEmpty(rawProjectId);
        if (projectId.isEmpty()) {
            return null;
        }
        if (!projectId.matches(PROJECT_ID_PATTERN)) {
            throw new ConfigurationException(DocViewBundle.message(INVALID_PROJECT_ID));
        }

        try {
            long parsedProjectId = Long.parseLong(projectId);
            if (parsedProjectId <= 0) {
                throw new ConfigurationException(DocViewBundle.message(INVALID_PROJECT_ID));
            }
            return parsedProjectId;
        } catch (NumberFormatException exception) {
            throw new ConfigurationException(DocViewBundle.message(INVALID_PROJECT_ID));
        }
    }

    public void reset() {
        YApiSettings settings = YApiSettings.getInstance(project);
        urlTextField.setText(IntegrationSettingValues.nullToEmpty(settings.getUrl()));
        projectIdTextField.setText(settings.getProjectId() == null ? "" : settings.getProjectId().toString());
        tokenTextField.setText(IntegrationSettingValues.nullToEmpty(settings.getToken()));
        savedProfiles = YApiProfiles.getInstance().snapshot();
        drafts.clear();
        drafts.addAll(savedProfiles);
        refreshProfiles(settings.getProfileId());
    }

    public void dispose() {
        tokenTextField.setText("");
    }

    private String secret() {
        char[] value = tokenTextField.getPassword();
        try {
            return new String(value);
        } finally {
            Arrays.fill(value, '\0');
        }
    }
}
