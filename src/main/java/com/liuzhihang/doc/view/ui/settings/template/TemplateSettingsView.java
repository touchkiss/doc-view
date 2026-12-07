package com.liuzhihang.doc.view.ui.settings.template;

import com.intellij.ui.ToolbarDecorator;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.table.JBTable;
import com.liuzhihang.doc.view.config.EasyDocConfig.CustomValue;
import com.liuzhihang.doc.view.config.EasyDocConfig.TemplateConfig;
import com.liuzhihang.doc.view.ui.inner.CustomTemplateAddView;

import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.Dimension;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

final class TemplateSettingsView {
    private JPanel panel;
    private JTextArea templateTextArea;
    private JPanel innerVariablePanel;
    private JPanel customVariablePanel;
    private JPanel templatePanel;
    private JRadioButton defaultRadioButton;
    private JRadioButton customRadioButton;
    private JTable innerTable;
    private JScrollPane innerScrollPane;
    private JTable customTable;

    private final Supplier<TemplateConfig> settings;

    TemplateSettingsView(TemplateTarget target, Supplier<TemplateConfig> settings) {
        this.settings = settings;
        DefaultTableModel variables = new DefaultTableModel(new String[]{"变量", "含义"}, 0);
        target.variables().forEach(entry -> variables.addRow(new String[]{entry.getKey(), entry.getValue()}));
        innerTable.setModel(variables);
        innerTable.setPreferredScrollableViewportSize(new Dimension(-1, innerTable.getRowHeight() * innerTable.getRowCount()));
        innerTable.setFillsViewportHeight(true);

        ButtonGroup mode = new ButtonGroup();
        mode.add(defaultRadioButton);
        mode.add(customRadioButton);
        customRadioButton.addItemListener(event -> setEditorEnabled(customRadioButton.isSelected()));
    }

    private void createUIComponents() {
        innerTable = readOnlyTable();
        innerScrollPane = new JBScrollPane(innerTable);
        customTable = readOnlyTable();
        customTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ToolbarDecorator toolbar = ToolbarDecorator.createDecorator(customTable);
        toolbar.setAddAction(button -> addVariable());
        toolbar.setRemoveAction(button -> removeSelectedVariable());
        customVariablePanel = toolbar.createPanel();
    }

    private static JTable readOnlyTable() {
        return new JBTable() {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void addVariable() {
        CustomTemplateAddView dialog = new CustomTemplateAddView();
        if (dialog.showAndGet()) {
            TemplateConfig config = settings.get();
            if (config.getCustomMap() == null) {
                config.setCustomMap(new TreeMap<>());
            }
            Map.Entry<String, CustomValue> entry = dialog.getEntry();
            config.getCustomMap().put(entry.getKey(), entry.getValue());
            refreshVariables(config.getCustomMap());
        }
    }

    private void removeSelectedVariable() {
        int row = customTable.getSelectedRow();
        Map<String, CustomValue> variables = settings.get().getCustomMap();
        if (row >= 0 && variables != null) {
            variables.remove(customTable.getValueAt(row, 0));
            refreshVariables(variables);
        }
    }

    private void refreshVariables(Map<String, CustomValue> variables) {
        DefaultTableModel model = new DefaultTableModel(new String[]{"变量", "类型", "自定义值"}, 0);
        if (variables != null) {
            variables.forEach((key, value) -> model.addRow(new String[]{key, value.getType().getDesc(), value.getValue()}));
        }
        customTable.setModel(model);
        customTable.getColumnModel().getColumn(0).setPreferredWidth((int) (customTable.getWidth() * 0.3));
    }

    private void setEditorEnabled(boolean enabled) {
        templateTextArea.setEnabled(enabled);
        customTable.setEnabled(enabled);
        templatePanel.setEnabled(enabled);
        customVariablePanel.setEnabled(enabled);
        innerTable.setEnabled(enabled);
        innerScrollPane.setEnabled(enabled);
        innerVariablePanel.setEnabled(enabled);
    }

    JComponent getComponent() {
        return panel;
    }

    boolean isDefault() {
        return defaultRadioButton.isSelected();
    }

    String getTemplate() {
        return templateTextArea.getText();
    }

    void reset(TemplateConfig config) {
        boolean useDefault = Boolean.TRUE.equals(config.getIsDefault());
        (useDefault ? defaultRadioButton : customRadioButton).setSelected(true);
        setEditorEnabled(!useDefault);
        templateTextArea.setText(config.getTemplate());
        refreshVariables(config.getCustomMap());
    }
}
