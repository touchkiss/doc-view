package com.liuzhihang.doc.view.ui.settings.comment;

import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.options.ConfigurationException;
import com.intellij.util.ui.FormBuilder;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;

import javax.swing.JComponent;
import javax.swing.JPanel;

public abstract class CommentSettingsConfigurable implements Configurable {
    private CommentSettingsEditor editor;
    private JPanel panel;

    protected abstract void configure(CommentSettingsEditor editor);

    @Override
    public final JComponent createComponent() {
        if (editor == null) {
            FormBuilder form = FormBuilder.createFormBuilder();
            editor = new CommentSettingsEditor(form);
            configure(editor);
            panel = form.addComponentFillVertically(new JPanel(), 0).getPanel();
            reset();
        }
        return panel;
    }

    @Override
    public final boolean isModified() {
        return editor != null && editor.isModified(EasyDocConfigComponent.currentSettings());
    }

    @Override
    public final void apply() throws ConfigurationException {
        if (editor != null) {
            editor.apply(EasyDocConfigComponent.currentSettings());
        }
    }

    @Override
    public final void reset() {
        if (editor != null) {
            editor.reset(EasyDocConfigComponent.currentSettings());
        }
    }

    @Override
    public final void disposeUIResources() {
        editor = null;
        panel = null;
    }
}
