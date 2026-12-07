package com.liuzhihang.doc.view.ui;

import com.intellij.find.editorHeaderActions.Utils;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionToolbar;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.actionSystem.ToggleAction;
import com.intellij.openapi.actionSystem.ex.ActionUtil;
import com.intellij.openapi.options.ShowSettingsUtil;
import com.intellij.util.ui.UIUtil;
import com.liuzhihang.doc.view.ui.settings.SettingsConfigurable;
import icons.DocViewIcons;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;

import static com.liuzhihang.doc.view.DocViewBundle.message;

/** Builds the popup toolbars. Document selection and popup lifetime are owned by the form. */
final class PreviewToolbars {
    private PreviewToolbars() {
    }

    static void installHeader(JPanel panel, Runnable closePopup) {
        DefaultActionGroup group = new DefaultActionGroup();
        group.add(new AnAction(message("action.settings"), message("action.settings.description"), DocViewIcons.SETTINGS) {
            @Override
            public void actionPerformed(@NotNull AnActionEvent event) {
                closePopup.run();
                ShowSettingsUtil.getInstance().showSettingsDialog(event.getProject(), SettingsConfigurable.class);
            }
        });
        group.addSeparator();
        group.add(new ToggleAction(message("action.pin"), message("action.pin.description"), DocViewIcons.PIN) {
            @Override
            public boolean isDumbAware() {
                return true;
            }

            @Override
            public boolean isSelected(@NotNull AnActionEvent event) {
                return PreviewForm.myIsPinned.get();
            }

            @Override
            public void setSelected(@NotNull AnActionEvent event, boolean selected) {
                PreviewForm.myIsPinned.set(selected);
            }

            @Override
            public @NotNull ActionUpdateThread getActionUpdateThread() {
                return ActionUpdateThread.BGT;
            }
        });
        install(panel, "DocViewRootToolbar", group, BorderLayout.EAST, null);
    }

    static void installEditor(JPanel panel, MarkdownPreviewPane markdown, PreviewForm form) {
        DefaultActionGroup left = new DefaultActionGroup();
        left.add(new ToggleAction(message("action.preview"), message("action.preview.markdown.description"),
                DocViewIcons.EDITOR_PREVIEW) {
            @Override
            public boolean isDumbAware() {
                return true;
            }

            @Override
            public boolean isSelected(@NotNull AnActionEvent event) {
                return markdown.isRendered();
            }

            @Override
            public void setSelected(@NotNull AnActionEvent event, boolean selected) {
                markdown.selectRendered(selected);
            }

            @Override
            public @NotNull ActionUpdateThread getActionUpdateThread() {
                return ActionUpdateThread.EDT;
            }
        });
        AnAction regenerate = new AnAction("重新生成注释") {
            @Override
            public @NotNull ActionUpdateThread getActionUpdateThread() {
                return ActionUpdateThread.EDT;
            }

            @Override
            public void update(@NotNull AnActionEvent event) {
                event.getPresentation().setEnabled(form.canRegenerateDescriptions());
            }

            @Override
            public void actionPerformed(@NotNull AnActionEvent event) {
                form.regenerateDescriptions();
            }
        };
        regenerate.getTemplatePresentation().putClientProperty(ActionUtil.SHOW_TEXT_IN_TOOLBAR, true);
        left.add(regenerate);
        install(panel, "DocViewEditorLeftToolbar", left, BorderLayout.WEST, UIUtil.getPanelBackground());

        DefaultActionGroup right = new DefaultActionGroup();
        right.add(command(message("action.upload"), message("action.upload.documents.description"),
                DocViewIcons.UPLOAD, form::uploadCurrentDocument));
        right.addSeparator();
        right.add(command(message("action.export"), message("action.export.markdown.description"),
                DocViewIcons.EXPORT, form::exportCurrentDocument));
        right.add(command(message("action.copy"), message("action.copy.clipboard.description"),
                DocViewIcons.COPY, form::copyCurrentDocument));
        install(panel, "DocViewEditorRightToolbar", right, BorderLayout.EAST, UIUtil.getPanelBackground());
    }

    static void installCatalog(JPanel panel, PreviewForm form) {
        DefaultActionGroup group = new DefaultActionGroup();
        group.add(command(message("action.export.all"), message("action.export.markdown.description"),
                DocViewIcons.EXPORT, form::exportAllDocuments));
        group.addSeparator();
        group.add(command(message("action.upload.all"), message("action.upload.all.description"),
                DocViewIcons.UPLOAD, form::uploadAllDocuments));
        install(panel, "DocViewMenuToolbar", group, BorderLayout.WEST, UIUtil.getTextFieldBackground());
    }

    private static AnAction command(String title, String description, Icon icon, Runnable run) {
        return new AnAction(title, description, icon) {
            @Override
            public void actionPerformed(@NotNull AnActionEvent event) {
                run.run();
            }
        };
    }

    private static void install(JPanel panel, String place, DefaultActionGroup group,
                                String position, @Nullable Color background) {
        ActionToolbar toolbar = ActionManager.getInstance().createActionToolbar(place, group, true);
        toolbar.setTargetComponent(panel);
        if (background != null) {
            toolbar.getComponent().setBackground(background);
            panel.setBackground(background);
        }
        PopupToolbarLayout.keepPreferredMinimumSize(toolbar);
        Utils.setSmallerFontForChildren(toolbar.getComponent());
        panel.add(toolbar.getComponent(), position);
    }
}
