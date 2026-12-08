package com.liuzhihang.doc.view.utils;

import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.dto.RequestHeader;
import com.liuzhihang.doc.view.dto.RequestParameter;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 根据 {@link DocView} 生成 curl 命令字符串.
 *
 * @author liuzhihang
 */
public final class CurlUtils {

    private static final int CONTINUATION_LENGTH_THRESHOLD = 120;

    private CurlUtils() {
    }

    /**
     * 构建 curl 命令 (不含 Markdown 代码块围栏).
     */
    public static String build(CodeDocument docView) {
        if (docView == null) {
            return "";
        }
        String method = docView.getMethod();
        String path = docView.getPath();
        if (StringUtils.isBlank(method) || StringUtils.isBlank(path)) {
            return "";
        }

        UrlBuildResult urlResult = buildUrl(docView);
        List<String> parts = new ArrayList<>();
        parts.add("curl -X " + method.toUpperCase(Locale.ROOT));
        parts.add("'" + urlResult.url + "'");

        appendHeaders(docView, parts);
        appendBody(docView, method, urlResult.formBodyParams, parts);

        return formatCommand(parts);
    }

    private static void appendHeaders(CodeDocument docView, List<String> parts) {
        if (CollectionUtils.isEmpty(docView.getHeaderList())) {
            return;
        }
        for (RequestHeader header : docView.getHeaderList()) {
            if (header == null || StringUtils.isBlank(header.getName())) {
                continue;
            }
            if (docView.getContentType() == ContentTypeEnum.MULTIPART && "Content-Type".equalsIgnoreCase(header.getName())) {
                continue;
            }
            String value = header.getValue() != null ? header.getValue() : "";
            parts.add("-H '" + header.getName() + ": " + escapeSingleQuoted(value) + "'");
        }
    }

    private static void appendBody(CodeDocument docView, String method, List<RequestParameter> formBodyParams, List<String> parts) {
        if (docView.getContentType() == ContentTypeEnum.MULTIPART) {
            for (var part : docView.getMultipartParts()) {
                String example = StringUtils.defaultString(part.schema().getExample());
                String field = part.schema().getName() + "=";
                if (part.file()) {
                    parts.add("-F '" + escapeSingleQuoted(field + "@" + example + ";type=" + part.contentType()) + "'");
                } else if ("application/json".equals(part.contentType())) {
                    // Keep semicolons inside JSON strings out of curl's form option syntax.
                    parts.add("-F '" + escapeSingleQuoted(field + example.replace(";", "\\u003b")
                            + ";type=" + part.contentType()) + "'");
                } else {
                    parts.add("--form-string '" + escapeSingleQuoted(field + example) + "'");
                }
            }
            return;
        }
        if (!isBodyMethod(method)) {
            return;
        }

        ContentTypeEnum contentType = docView.getContentType();
        if (contentType == ContentTypeEnum.JSON && StringUtils.isNotBlank(docView.getReqBodyExample())) {
            if (!hasContentTypeHeader(parts)) {
                parts.add("-H 'Content-Type: application/json'");
            }
            parts.add("-d '" + escapeSingleQuoted(docView.getReqBodyExample().trim()) + "'");
            return;
        }

        if (contentType != ContentTypeEnum.FORM && StringUtils.isBlank(docView.getReqFormExample())) {
            return;
        }
        appendFormBody(docView.getReqFormExample(), formBodyParams, parts);
    }

    private static void appendFormBody(String formExample, List<RequestParameter> params, List<String> parts) {
        if (!params.isEmpty()) {
            for (RequestParameter param : params) {
                String name = param.getName();
                if (StringUtils.isBlank(name)) {
                    continue;
                }
                String example = param.getExample() != null ? param.getExample() : "";
                parts.add("-d '" + escapeSingleQuoted(name + "=" + example) + "'");
            }
            return;
        }
        if (StringUtils.isNotBlank(formExample)) {
            for (String pair : formExample.split("&")) {
                if (StringUtils.isNotBlank(pair)) {
                    parts.add("-d '" + escapeSingleQuoted(pair) + "'");
                }
            }
        }
    }

    private static boolean hasContentTypeHeader(List<String> parts) {
        for (String part : parts) {
            if (part.startsWith("-H 'Content-Type:") || part.startsWith("-H \"Content-Type:")) {
                return true;
            }
        }
        return false;
    }

    private static UrlBuildResult buildUrl(CodeDocument docView) {
        var example = RequestExamplePath.resolve(docView);
        List<RequestParameter> nonPathParams = example.remaining();

        boolean multipart = docView.getContentType() == ContentTypeEnum.MULTIPART;
        boolean queryOnUrl = !isBodyMethod(docView.getMethod()) || docView.getContentType() == ContentTypeEnum.JSON || multipart;

        StringBuilder url = new StringBuilder("{{host}}").append(example.path());
        List<RequestParameter> formBodyParams = new ArrayList<>();

        if (queryOnUrl && !nonPathParams.isEmpty()) {
            url.append(multipart && example.path().contains("?") ? "&" : "?");
            appendQueryParameters(url, nonPathParams, multipart);
        } else {
            formBodyParams.addAll(nonPathParams);
        }

        return new UrlBuildResult(url.toString(), formBodyParams);
    }

    private static void appendQueryParameters(StringBuilder url, List<RequestParameter> params, boolean encode) {
        for (int i = 0; i < params.size(); i++) {
            if (i > 0) {
                url.append("&");
            }
            RequestParameter param = params.get(i);
            String value = StringUtils.defaultString(param.getExample());
            url.append(encode ? RequestExamplePath.encode(param.getName()) : param.getName()).append("=")
                    .append(encode ? RequestExamplePath.encode(value) : value);
        }
    }

    private static boolean isBodyMethod(String method) {
        if (StringUtils.isBlank(method)) {
            return false;
        }
        String upper = method.toUpperCase(Locale.ROOT);
        return "POST".equals(upper) || "PUT".equals(upper) || "PATCH".equals(upper);
    }

    private static String formatCommand(List<String> parts) {
        if (parts.isEmpty()) {
            return "";
        }
        int totalLength = parts.stream().mapToInt(String::length).sum();
        if (parts.size() <= 3 && totalLength <= CONTINUATION_LENGTH_THRESHOLD) {
            return String.join(" ", parts);
        }
        StringBuilder builder = new StringBuilder(parts.get(0));
        for (int i = 1; i < parts.size(); i++) {
            builder.append(" \\\n  ").append(parts.get(i));
        }
        return builder.toString();
    }

    public static String escapeSingleQuoted(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("'", "'\\''");
    }

    private static final class UrlBuildResult {
        private final String url;
        private final List<RequestParameter> formBodyParams;

        private UrlBuildResult(String url, List<RequestParameter> formBodyParams) {
            this.url = url;
            this.formBodyParams = formBodyParams;
        }
    }
}
