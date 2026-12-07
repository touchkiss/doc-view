package com.liuzhihang.doc.view.ui.settings;

import com.alibaba.fastjson2.JSONObject;
import com.intellij.openapi.project.ProjectManager;
import com.intellij.ui.CollectionListModel;
import com.intellij.ui.ToolbarDecorator;
import com.intellij.ui.components.JBList;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.ui.inner.WordMapAddView;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListSelectionModel;
import java.awt.Component;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

final class DictionaryEditor {
    private final EasyDocConfig settings;
    private DictionaryDraft draft;
    private final JBList<String> projects = new JBList<>();
    private final JBList<Map.Entry<String, String>> globalTerms = termList();
    private final JBList<Map.Entry<String, String>> projectTerms = termList();
    final JPanel globalPanel;
    final JPanel projectPanel = new JPanel(new GridLayout(1, 2));

    DictionaryEditor(EasyDocConfig settings) {
        this.settings = settings;
        globalPanel = editPanel(globalTerms, false);
        projects.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ToolbarDecorator projectToolbar = ToolbarDecorator.createDecorator(projects);
        projectToolbar.disableAddAction().disableRemoveAction().disableUpDownActions();
        projectPanel.add(projectToolbar.createPanel());
        projectPanel.add(editPanel(projectTerms, true));
        projects.addListSelectionListener(event -> refreshTerms(projectTerms, true));
        reset();
    }

    private static JBList<Map.Entry<String, String>> termList() {
        var list = new JBList<Map.Entry<String, String>>();
        list.setEmptyText("请添加单词映射");
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                         boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                if (value instanceof Map.Entry<?, ?> entry) {
                    setText(entry.getKey() + " -> " + entry.getValue());
                }
                return this;
            }
        });
        return list;
    }

    private JPanel editPanel(JBList<Map.Entry<String, String>> list, boolean projectScoped) {
        var toolbar = ToolbarDecorator.createDecorator(list);
        toolbar.disableUpDownActions();
        toolbar.setAddAction(button -> {
            String project = projectScoped ? projects.getSelectedValue() : null;
            if (projectScoped && project == null) {
                return;
            }
            var dialog = new WordMapAddView();
            if (dialog.showAndGet()) {
                var mapping = dialog.getMapping();
                draft.edit(project, mapping.getKey(), mapping.getValue());
                refreshTerms(list, projectScoped);
            }
        });
        toolbar.setRemoveAction(button -> {
            String project = projectScoped ? projects.getSelectedValue() : null;
            var entry = list.getSelectedValue();
            if (entry != null && (!projectScoped || project != null)) {
                draft.edit(project, entry.getKey(), null);
                refreshTerms(list, projectScoped);
            }
        });
        return toolbar.createPanel();
    }

    private void refreshTerms(JBList<Map.Entry<String, String>> list, boolean projectScoped) {
        String project = projectScoped ? projects.getSelectedValue() : null;
        list.setModel(new CollectionListModel<>(projectScoped && project == null
                ? List.of() : draft.entries(project).entrySet()));
    }

    void reset() {
        String selected = projects.getSelectedValue();
        var open = Arrays.stream(ProjectManager.getInstance().getOpenProjects()).map(EasyDocConfig::projectKey).toList();
        draft = new DictionaryDraft(settings, open);
        projects.setModel(new CollectionListModel<>(draft.projectKeys()));
        if (selected != null && draft.projectKeys().contains(selected)) {
            projects.setSelectedValue(selected, true);
        } else if (!draft.projectKeys().isEmpty()) {
            projects.setSelectedIndex(0);
        }
        refreshTerms(globalTerms, false);
        refreshTerms(projectTerms, true);
    }

    boolean isModified() {
        return draft.isModified();
    }

    void apply() {
        draft.applyTo(settings);
        reset();
    }

    void exportTo(JSONObject json) {
        var snapshot = draft.preview(settings);
        snapshot.mergeProject();
        json.put("wordMap", snapshot.getWordMap());
        json.put("projectWordMap", snapshot.getProjectWordMap());
    }
}
