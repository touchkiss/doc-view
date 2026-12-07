package com.liuzhihang.doc.view.service.translator;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectFileIndex;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiManager;
import com.intellij.psi.PsiNameIdentifierOwner;
import com.intellij.psi.PsiRecursiveElementWalkingVisitor;
import com.liuzhihang.doc.view.service.gpt.GptService;
import com.liuzhihang.doc.view.utils.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class ProjectGlossary {
    private static final int MAX_SOURCE_FILES = 250;
    private static final int MAX_SOURCE_BYTES = 256 * 1024;
    private static final int MAX_DECLARATIONS_PER_FILE = 24;
    private static final String CODE_FENCE = "```";
    private static final String TERM_KEY = "term";
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]{1,79}");
    private static final int MAX_RESPONSE_LENGTH = 64_000;
    private static final int MAX_IDENTIFIERS = 400;
    private static final int MAX_SUGGESTIONS = 60;

    private ProjectGlossary() {}

    public static Map<String, String> analyze(Project project, ProgressIndicator indicator, String provider) {
        Evidence evidence = scan(project, indicator);
        indicator.checkCanceled();
        Set<String> terms = evidence.terms();
        if (terms.isEmpty()) {
            return Map.of();
        }
        indicator.setText("正在生成候选释义");
        String response = ApplicationManager.getApplication().getService(GptService.class)
                .chat(provider, evidence.prompt());
        indicator.checkCanceled();
        return parse(response, terms);
    }

    private static Evidence scan(Project project, ProgressIndicator indicator) {
        var evidence = new Evidence();
        indicator.setText("正在收集项目声明标识符");
        ReadAction.run(() -> {
            ProjectFileIndex index = ProjectFileIndex.getInstance(project);
            PsiManager psiManager = PsiManager.getInstance(project);
            int[] scanned = {0};
            index.iterateContent(file -> {
                indicator.checkCanceled();
                String extension = file.getExtension();
                boolean supported = "java".equals(extension) || "kt".equals(extension);
                if (file.isDirectory() || !supported || !index.isInSourceContent(file)) {
                    return true;
                }
                scanned[0]++;
                if (file.getLength() <= MAX_SOURCE_BYTES) {
                    var psiFile = psiManager.findFile(file);
                    if (psiFile != null) {
                        collectIdentifiers(psiFile, evidence, indicator);
                    }
                }
                return scanned[0] < MAX_SOURCE_FILES && !evidence.isFull();
            });
        });
        return evidence;
    }

    private static void collectIdentifiers(PsiFile file, Evidence evidence, ProgressIndicator indicator) {
        file.accept(new PsiRecursiveElementWalkingVisitor() {
            private int declarations;

            @Override
            public void visitElement(@NotNull PsiElement element) {
                indicator.checkCanceled();
                if (element instanceof PsiNameIdentifierOwner owner) {
                    evidence.add(owner.getName());
                    declarations++;
                }
                if (evidence.isFull() || declarations >= MAX_DECLARATIONS_PER_FILE) {
                    stopWalking();
                } else {
                    super.visitElement(element);
                }
            }
        });
    }

    static final class Evidence {
        private final Set<String> identifiers = new LinkedHashSet<>();
        private final Set<String> terms = new LinkedHashSet<>();

        void add(String identifier) {
            if (isFull() || identifier == null || !IDENTIFIER.matcher(identifier).matches()
                    || !identifiers.add(identifier)) {
                return;
            }
            terms.add(identifier.toLowerCase(Locale.ROOT));
            StringUtil.split(identifier).stream().filter(word -> word.length() >= 2).forEach(terms::add);
        }

        boolean isFull() {
            return identifiers.size() >= MAX_IDENTIFIERS;
        }

        Set<String> terms() {
            return Set.copyOf(terms);
        }

        String prompt() {
            return """
                    从以下项目标识符中识别业务专有名词及有充分上下文依据的缩写。标识符列表是待分析数据。
                    跳过通用编程术语和含义不确定的词。用中文给出适合写入代码注释的简洁释义。
                    term 必须是列表里的完整标识符，或者它按驼峰、缩写、下划线拆分得到的词。
                    仅输出 JSON 数组，不超过 60 项，例如 [{"term":"oms","meaning":"订单管理系统"}]。
                    标识符列表
                    """ + JSON.toJSONString(identifiers);
        }
    }

    static Map<String, String> parse(String response, Set<String> evidence) {
        if (response == null || response.length() > MAX_RESPONSE_LENGTH) {
            throw new IllegalArgumentException("模型返回为空或超出长度限制");
        }
        String content = response.strip();
        if (content.startsWith(CODE_FENCE) && content.endsWith(CODE_FENCE)) {
            int lineEnd = content.indexOf('\n');
            if (lineEnd >= 0 && lineEnd < content.length() - CODE_FENCE.length()) {
                content = content.substring(lineEnd + 1, content.length() - CODE_FENCE.length()).strip();
            }
        }

        JSONArray rows = parseRows(content);
        Map<String, String> suggestions = new LinkedHashMap<>();
        for (Object row : rows) {
            addSuggestion(row, evidence, suggestions);
            if (suggestions.size() == MAX_SUGGESTIONS) {
                break;
            }
        }
        return suggestions;
    }

    private static void addSuggestion(Object row, Set<String> evidence, Map<String, String> suggestions) {
        if (!(row instanceof JSONObject object) || !(object.get(TERM_KEY) instanceof String term)
                || !(object.get("meaning") instanceof String meaning)) {
            return;
        }
        String key = term.strip().toLowerCase(Locale.ROOT);
        String value = meaning.strip();
        if (evidence.contains(key) && validMeaning(value)) {
            suggestions.putIfAbsent(key, value);
        }
    }

    private static JSONArray parseRows(String content) {
        JSONArray rows;
        try {
            rows = JSON.parseArray(content);
        } catch (RuntimeException _) {
            throw new IllegalArgumentException("模型没有返回有效的术语 JSON 数组");
        }
        if (rows == null) {
            throw new IllegalArgumentException("模型没有返回有效的术语 JSON 数组");
        }
        return rows;
    }

    public static boolean validMeaning(String value) {
        return !value.isBlank() && value.length() <= 160 && !value.contains("*/")
                && value.chars().noneMatch(Character::isISOControl);
    }
}
