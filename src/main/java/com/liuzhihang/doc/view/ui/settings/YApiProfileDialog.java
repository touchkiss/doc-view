package com.liuzhihang.doc.view.ui.settings;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.ValidationInfo;
import com.intellij.ui.components.JBPasswordField;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import com.liuzhihang.doc.view.config.YApiProfiles;

import javax.swing.JComponent;
import java.util.List;
import java.util.UUID;

final class YApiProfileDialog extends DialogWrapper {
    private final JBTextField name = new JBTextField(28);
    private final JBTextField site = new JBTextField(28);
    private final JBTextField projectId = new JBTextField(16);
    private final JBPasswordField token = new JBPasswordField();
    private final String id;
    private final List<YApiProfiles.Entry> entries;

    YApiProfileDialog(Project project, YApiProfiles.Entry entry, List<YApiProfiles.Entry> entries) {
        super(project);
        this.entries = entries;
        id = entry.getId() == null ? UUID.randomUUID().toString() : entry.getId();
        name.setText(entry.getName());
        site.setText(entry.getUrl());
        projectId.setText(entry.getProjectId() > 0 ? Long.toString(entry.getProjectId()) : "");
        token.setText(entry.getToken());
        setTitle("共享 YApi Token");
        init();
    }

    @Override
    protected JComponent createCenterPanel() {
        return FormBuilder.createFormBuilder().addLabeledComponent("名称（可选）", name)
                .addLabeledComponent("YApi 站点", site).addLabeledComponent("YApi 项目 ID", projectId)
                .addLabeledComponent("Token", token).getPanel();
    }

    YApiProfiles.Entry entry() {
        return new YApiProfiles.Entry(id, name.getText().trim(), YApiProfiles.baseUri(site.getText()).toString(),
                Long.parseLong(projectId.getText().trim()), new String(token.getPassword()).trim());
    }

    @Override
    protected ValidationInfo doValidate() {
        try {
            YApiProfiles.baseUri(site.getText());
        } catch (IllegalArgumentException invalid) {
            return new ValidationInfo(invalid.getMessage(), site);
        }
        try {
            if (Long.parseLong(projectId.getText().trim()) <= 0) {
                return new ValidationInfo("请输入正整数项目 ID", projectId);
            }
        } catch (NumberFormatException invalid) {
            return new ValidationInfo("请输入正整数项目 ID", projectId);
        }
        var value = entry();
        if (value.getToken().isEmpty()) {
            return new ValidationInfo("请输入项目 token", token);
        }
        for (var existing : entries) {
            if (!id.equals(existing.getId()) && value.getUrl().equals(existing.getUrl())
                    && value.getProjectId() == existing.getProjectId()) {
                return new ValidationInfo("列表中已存在此站点和项目，请编辑已有项", projectId);
            }
        }
        return null;
    }
}
