package com.liuzhihang.doc.view.action.toolbar.preview;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.popup.JBPopup;
import com.liuzhihang.doc.view.DocViewBundle;
import com.liuzhihang.doc.view.ui.DocViewDataKeys;
import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.utils.NotificationUtil;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;

/**
 * Preview 右侧复制
 *
 * @author liuzhihang
 * @date 2021/10/23 22:31
 */
public class PreviewRightCopyAction extends AnAction {
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {

        // 获取当前project对象
        Project project = e.getProject();
        JBPopup popup = e.getData(DocViewDataKeys.PREVIEW_POPUP);
        CodeDocument currentDocView = e.getData(DocViewDataKeys.PREVIEW_CURRENT_DOC_VIEW);
        String currentMarkdownText = e.getData(DocViewDataKeys.PREVIEW_MARKDOWN_TEXT);

        if (popup == null || project == null || currentDocView == null || currentMarkdownText == null) {
            return;
        }

        StringSelection selection = new StringSelection(currentMarkdownText);
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(selection, selection);

        NotificationUtil.notifyInfo(project, DocViewBundle.message("notify.copy.success", currentDocView.getName()));

    }


}
