package com.liuzhihang.doc.view.render;

import com.intellij.openapi.project.Project;
import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.utils.CurlHostUtils;
import com.liuzhihang.doc.view.utils.CurlUtils;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import com.liuzhihang.doc.view.utils.RequestExamplePath;
import com.liuzhihang.doc.view.utils.RestRequestBuilder;
import org.apache.commons.lang3.StringUtils;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class MarkdownExamples {
    private MarkdownExamples() {
    }

    public static String curlMarkdown(CodeDocument docView) {
        // Keep empty/non-HTTP documents independent of PSI, as before the explicit-project overload.
        if (StringUtils.isBlank(CurlUtils.build(docView))) {
            return "";
        }
        return curlMarkdown(docView.getPsiClass().getProject(), docView);
    }

    public static String curlMarkdown(Project project, CodeDocument docView) {
        String curl = CurlUtils.build(docView);
        if (StringUtils.isBlank(curl)) {
            return "";
        }
        // 文档中的 curl 示例使用独立的域名配置, 默认为 {{host}} 即保持占位符不变
        curl = CurlHostUtils.applyDocHost(project, curl);
        return "```bash\n" + curl + "\n```\n\n";
    }

    public static String requestExample(CodeDocument docView) {
        if (docView.getContentType() == ContentTypeEnum.MULTIPART) {
            return codeBlock("http", RestRequestBuilder.build(docView, false).stripTrailing());
        }
        String form = codeBlock("Form", docView.getReqFormExample());
        String body = codeBlock("JSON", docView.getReqBodyExample());
        var example = RequestExamplePath.resolve(docView);
        String requestLine = "";
        if (example.hasPathVariables() && StringUtils.isNotBlank(docView.getMethod())) {
            String path = example.path();
            String method = docView.getMethod().toUpperCase(Locale.ROOT);
            boolean queryOnUrl = !Set.of("POST", "PUT", "PATCH").contains(method)
                    || docView.getContentType() == ContentTypeEnum.JSON;
            if (queryOnUrl) {
                String query = example.remaining().stream()
                        .map(p -> RequestExamplePath.encode(p.getName()) + "="
                                + RequestExamplePath.encode(StringUtils.defaultString(p.getExample())))
                        .collect(Collectors.joining("&"));
                if (!query.isEmpty()) {
                    path += (path.contains("?") ? "&" : "?") + query;
                }
                form = "";
            }
            requestLine = codeBlock("http", method + " " + path);
        }
        return Stream.of(requestLine, form, body)
                .filter(StringUtils::isNotEmpty).collect(Collectors.joining("\n\n"));
    }

    public static String responseExample(String example) {
        String block = codeBlock("JSON", example);
        return block.isEmpty() ? "" : block + "\n\n";
    }

    private static String codeBlock(String language, String content) {
        return StringUtils.isBlank(content) ? "" : "```" + language + "\n" + content + "\n```";
    }
}
