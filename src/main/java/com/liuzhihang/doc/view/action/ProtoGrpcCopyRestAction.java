package com.liuzhihang.doc.view.action;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.liuzhihang.doc.view.utils.*;
import org.jetbrains.annotations.NotNull;
import java.awt.datatransfer.StringSelection;
import java.util.regex.*;

public abstract class ProtoGrpcCopyRestAction extends ProtoGrpcCopyCurlAction {
    private static final Pattern PACKAGE_DECLARATION = Pattern.compile("(?m)^\\s*package\\s+([\\w.]+)\\s*;");

    /**
     * Returns whether the generated request includes RPC and field comments.
     * @return whether descriptions are included
     */
    protected abstract boolean descriptions();

    @Override
    public void update(@NotNull AnActionEvent event) {
        super.update(event);
        if (!event.getPresentation().isEnabled() && descriptions() && ProtoPluginSupport.isAvailable()) {
            var selection = ActionSelection.from(event);
            if (event.getProject() != null && selection.editor() != null && ProtoGrpcJson5.isRpc(selection.element())) {
                event.getPresentation().setEnabledAndVisible(true);
            }
        }
    }

    @Override public void actionPerformed(@NotNull AnActionEvent event) {
        Project project = event.getData(CommonDataKeys.PROJECT);
        var selection = ActionSelection.from(event);
        PsiFile file = selection.file();
        Editor editor = selection.editor();
        if (project == null || file == null || editor == null) {
            return;
        }
        boolean json5 = descriptions();
        if (json5 && ProtoPluginSupport.isAvailable() && !DumbService.isDumb(project)) {
            PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument());
            var source = ProtoGrpcJson5.build(ActionSelection.from(event).element());
            if (source != null) {
                String request = GrpcRestRequestBuilder.build(CurlHostUtils.grpcHost(project), source.service(),
                        source.method(), source.body(), source.comment());
                copy(project, source.method(), request);
                return;
            }
        }
        String[] signature = ProtoGrpcUtils.extractMethodSignature(editor, file);
        if (signature == null) { NotificationUtil.notifyError(project, "无法识别 gRPC 方法"); return; }
        Matcher pkg = PACKAGE_DECLARATION.matcher(file.getText());
        String service = (pkg.find() ? pkg.group(1) + "." : "") + signature[0];
        String methodComment = json5 ? ProtoGrpcUtils.extractMethodComment(editor) : null;
        String request = GrpcRestRequestBuilder.build(CurlHostUtils.grpcHost(project), service, signature[1],
                ProtoGrpcUtils.parseMessageFields(file, signature[2]), json5, methodComment);
        copy(project, signature[1], request);
    }

    private static void copy(Project project, String method, String request) {
        CopyPasteManager.getInstance().setContents(new StringSelection(request));
        NotificationUtil.notifyInfo(project, "已复制 gRPC HTTP Client 请求：" + method);
    }
    public static final class Json extends ProtoGrpcCopyRestAction { @Override protected boolean descriptions() { return false; } }
    public static final class Json5 extends ProtoGrpcCopyRestAction { @Override protected boolean descriptions() { return true; } }
}
