package com.liuzhihang.doc.view.action;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;
import com.liuzhihang.doc.view.constant.TranslationConstant;
import com.liuzhihang.doc.view.exception.ModelRequestException;
import com.liuzhihang.doc.view.service.gpt.GptService;
import com.liuzhihang.doc.view.service.translator.ProjectGlossary;
import com.liuzhihang.doc.view.ui.GlossaryReviewDialog;
import com.liuzhihang.doc.view.utils.HttpUtils;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public final class AnalyzeProjectTermsAction extends AnAction {
    private static final String DIALOG_TITLE = "AI 分析项目术语";

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent event) {
        Project project = event.getProject();
        event.getPresentation().setEnabledAndVisible(project != null && !DumbService.isDumb(project));
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent event) {
        Project project = event.getProject();
        if (project == null) {
            return;
        }
        var application = ApplicationManager.getApplication();
        EasyDocConfig config = application.getService(EasyDocConfigComponent.class).getState();
        String endpoint = config.getOpenAiApiUrl();
        boolean compatibleModelConfigured = !blank(endpoint)
                && (!blank(config.getOpenAiApiKey()) || HttpUtils.isLoopback(GptService.endpointHost(endpoint)));
        boolean glm = TranslationConstant.CHATGLM_GPT.equals(config.getTranslator())
                || !compatibleModelConfigured && !blank(config.getChatGlmApiKey());
        String provider = glm ? TranslationConstant.CHATGLM_GPT : TranslationConstant.OPENAI_GPT;
        if (glm ? blank(config.getChatGlmApiKey()) : !compatibleModelConfigured) {
            Messages.showErrorDialog(project, "请先在 Doc View 的源码注释设置中配置通用大模型或智谱清言。",
                    DIALOG_TITLE);
            return;
        }
        if (!confirmAnalysis(project, config, glm)) {
            return;
        }

        new Task.Backgroundable(project, "分析项目术语", true) {
            private Map<String, String> suggestions = Map.of();
            private String error;

            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                indicator.setIndeterminate(true);
                try {
                    suggestions = ProjectGlossary.analyze(project, indicator, provider);
                } catch (com.intellij.openapi.progress.ProcessCanceledException e) {
                    throw e;
                } catch (IllegalArgumentException | ModelRequestException e) {
                    error = e.getMessage();
                } catch (RuntimeException _) {
                    error = "模型请求失败，请检查地址、密钥、模型名称和网络连接。";
                }
            }

            @Override
            public void onSuccess() {
                if (project.isDisposed()) {
                    return;
                }
                if (error != null) {
                    Messages.showErrorDialog(project, error, DIALOG_TITLE);
                } else if (suggestions.isEmpty()) {
                    Messages.showInfoMessage(project, "未找到可保存的术语。", DIALOG_TITLE);
                } else {
                    new GlossaryReviewDialog(project, config, suggestions).show();
                }
            }
        }.queue();
    }

    private static boolean confirmAnalysis(Project project, EasyDocConfig config, boolean glm) {
        String destination = glm ? "智谱清言（open.bigmodel.cn）" : GptService.endpointHost(config.getOpenAiApiUrl());
        return Messages.showOkCancelDialog(project,
                "从项目 Java 和 Kotlin 源码抽取最多 400 个声明标识符，发送给"
                        + destination + "。确认后可审阅释义并选择保存范围。",
                DIALOG_TITLE, "开始分析", "取消", Messages.getQuestionIcon()) == Messages.OK;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
