package com.liuzhihang.doc.view.action.toolbar.preview;

import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.popup.JBPopup;
import com.liuzhihang.doc.view.action.toolbar.AbstractToolbarUploadAction;
import com.liuzhihang.doc.view.ui.DocViewDataKeys;
import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.ui.PreviewForm;
import com.liuzhihang.doc.view.ui.UploadPlatformPopup;
import org.jetbrains.annotations.NotNull;

import javax.swing.JPanel;
import java.util.List;

/**
 * Preview 上传全部
 *
 * @author liuzhihang
 * @date 2021/10/23 22:31
 */
public class MenuUploadAllAction extends AbstractToolbarUploadAction {
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {

        // 获取当前project对象
        Project project = e.getProject();
        JBPopup popup = e.getData(DocViewDataKeys.PREVIEW_POPUP);
        List<CodeDocument> docViewList = e.getData(DocViewDataKeys.PREVIEW_DOC_VIEW_LIST);
        JPanel previewToolbarPanel = e.getData(DocViewDataKeys.PREVIEW_TOOLBAR_PANEL);

        if (popup == null || project == null || docViewList == null || previewToolbarPanel == null) {
            return;
        }

        PreviewForm.myIsPinned.set(true);
        UploadPlatformPopup.show(project, previewToolbarPanel, service -> {
            if (!popup.isDisposed()) {
                service.upload(project, docViewList);
            }
        });
    }
}
