package com.liuzhihang.doc.view.action;

import com.google.gson.JsonParseException;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.SyntheticElement;
import com.intellij.psi.util.PsiTreeUtil;
import com.liuzhihang.doc.view.utils.ClipboardJson5;
import com.liuzhihang.doc.view.utils.CustomPsiUtils;
import com.liuzhihang.doc.view.utils.DocViewBackgroundTasks;
import com.liuzhihang.doc.view.utils.NotificationUtil;
import com.liuzhihang.doc.view.utils.ProtoMessageResolver;
import org.jetbrains.annotations.NotNull;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.util.List;

public final class ClipboardJson5Action extends AnAction {
    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent event) {
        boolean available = false;
        if (ready(event.getProject())) {
            var selection = ActionSelection.from(event);
            available = CustomPsiUtils.isProtoFile(selection.file()) || javaClass(selection) != null;
        }
        event.getPresentation().setEnabledAndVisible(available);
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent event) {
        Project project = event.getProject();
        if (!ready(project)) return;

        PsiDocumentManager.getInstance(project).commitAllDocuments();
        var selection = ActionSelection.from(event);
        var file = selection.file();
        if (file == null) return;

        var clipboard = CopyPasteManager.getInstance();
        String input = clipboard.getContents(DataFlavor.stringFlavor);
        if (input == null || input.isBlank()) {
            NotificationUtil.notifyWarn(project, "剪贴板中没有 JSON 文本");
            return;
        }

        DocViewBackgroundTasks.runReadTask(project, "为剪贴板 JSON 添加注释", true, indicator ->
                file.isValid() ? ClipboardJson5.convert(input, () -> sourceClasses(selection)) : null,
                output -> {
                    if (output == null) {
                        NotificationUtil.notifyWarn(project, "无法确定字段所属的类型，请在编辑器中右键目标类或 message");
                        return;
                    }
                    if (!input.equals(clipboard.getContents(DataFlavor.stringFlavor))) {
                        NotificationUtil.notifyWarn(project, "转换期间剪贴板已更新");
                        return;
                    }
                    clipboard.setContents(new StringSelection(output));
                    NotificationUtil.notifyInfo(project, "JSON5 已复制到剪贴板");
                },
                error -> NotificationUtil.notifyError(project, error instanceof JsonParseException
                        ? "剪贴板内容必须是有效、无重复字段名的 JSON"
                        : "无法读取源码字段注释"));
    }

    private static boolean ready(Project project) {
        return project != null && !project.isDisposed() && !DumbService.isDumb(project);
    }

    private static List<PsiClass> sourceClasses(ActionSelection selection) {
        var file = selection.file();
        if (CustomPsiUtils.isProtoFile(file)) {
            return ProtoMessageResolver.candidateClasses(file, selection.element());
        }
        var type = javaClass(selection);
        return type == null ? List.of() : List.of(type);
    }

    private static PsiClass javaClass(ActionSelection selection) {
        if (!(selection.file() instanceof PsiJavaFile file)) return null;
        var type = PsiTreeUtil.getParentOfType(selection.declaration(), PsiClass.class, false);
        if (type == null && new ActionSelection(file, null).declaration() instanceof PsiClass fileClass) {
            type = fileClass;
        }
        return type == null || type instanceof SyntheticElement || type.isAnnotationType() || type.isEnum() ? null : type;
    }
}
