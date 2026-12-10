package com.liuzhihang.doc.view.utils;

import com.google.gson.*;
import com.liuzhihang.doc.view.dto.*;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import com.liuzhihang.doc.view.render.Json5ExampleRenderer;
import org.apache.commons.lang3.StringUtils;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Renders an HTTP Client request from the same endpoint data as Copy cURL. */
public final class RestRequestBuilder {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private RestRequestBuilder() {}

    public static String build(CodeDocument doc, boolean json5) {
        if (doc == null || StringUtils.isBlank(doc.getMethod()) || StringUtils.isBlank(doc.getPath())) {
            return "";
        }
        String method = doc.getMethod().toUpperCase(Locale.ROOT);
        boolean bodyMethod = Set.of("POST", "PUT", "PATCH").contains(method);
        boolean json = doc.getContentType() == ContentTypeEnum.JSON;
        boolean multipart = doc.getContentType() == ContentTypeEnum.MULTIPART;
        var example = RequestExamplePath.resolve(doc);
        String path = example.path();
        List<String> params = example.remaining().stream()
                .map(p -> multipart
                        ? RequestExamplePath.encode(p.getName()) + "=" + RequestExamplePath.encode(StringUtils.defaultString(p.getExample()))
                        : p.getName() + "=" + StringUtils.defaultString(p.getExample())).toList();
        StringBuilder out = new StringBuilder("### ").append(StringUtils.defaultString(doc.getName()).replace('\n', ' ').replace('\r', ' ')).append('\n')
                .append(method).append(" {{host}}").append(path);
        if ((!bodyMethod || json || multipart) && !params.isEmpty()) {
            out.append(path.contains("?") ? "&" : "?").append(String.join("&", params));
        }
        out.append('\n');
        boolean contentType = false;
        if (doc.getHeaderList() != null) {
            for (RequestHeader h : doc.getHeaderList()) {
                if (h == null || StringUtils.isBlank(h.getName())) {
                    continue;
                }
                if ("Content-Type".equalsIgnoreCase(h.getName())) {
                    if (multipart) {
                        continue;
                    }
                    contentType = true;
                }
                out.append(h.getName()).append(": ").append(StringUtils.defaultString(h.getValue())).append('\n');
            }
        }
        String body = "";
        if (multipart) {
            String boundary = "DocViewBoundary";
            while (containsBoundary(doc, boundary)) {
                boundary += "_";
            }
            out.append("Content-Type: multipart/form-data; boundary=").append(boundary).append('\n');
            body = multipartBody(doc, boundary);
        } else if (bodyMethod && json && StringUtils.isNotBlank(doc.getReqBodyExample())) {
            body = doc.getReqBodyExample().trim();
            if (json5) {
                try { body = commentedJson(body, doc.getReqBody()); }
                catch (JsonParseException ignored) { /* preserve the generated example */ }
            }
            if (!contentType) {
                out.append("Content-Type: application/json\n");
            }
        } else if (bodyMethod && !json) {
            body = params.isEmpty() ? StringUtils.defaultString(doc.getReqFormExample()) : String.join("&", params);
            if (!body.isBlank() && !contentType) {
                out.append("Content-Type: application/x-www-form-urlencoded\n");
            }
        }
        if (!body.isBlank()) {
            out.append('\n').append(body).append('\n');
        }
        return out.toString();
    }

    private static boolean containsBoundary(CodeDocument doc, String boundary) {
        return doc.getMultipartParts().stream().anyMatch(part ->
                StringUtils.contains(part.schema().getExample(), "--" + boundary));
    }

    private static String multipartBody(CodeDocument doc, String boundary) {
        StringBuilder body = new StringBuilder();
        for (MultipartPart part : doc.getMultipartParts()) {
            String name = part.schema().getName().replace("\\", "\\\\").replace("\"", "\\\"")
                    .replace("\r", "%0D").replace("\n", "%0A");
            body.append("--").append(boundary).append('\n')
                    .append("Content-Disposition: form-data; name=\"").append(name).append('"');
            if (part.file()) {
                body.append("; filename=\"example.bin\"");
            }
            body.append("\nContent-Type: ").append(part.contentType()).append("\n\n");
            if (part.file()) {
                body.append("< ");
            }
            body.append(StringUtils.defaultString(part.schema().getExample())).append('\n');
        }
        return body.append("--").append(boundary).append("--").toString();
    }

    public static String commentedJson(String json, SchemaNode schema) {
        return commentedJson(JsonParser.parseString(json), schema, RestRequestBuilder::findField, SchemaNode::getDesc);
    }

    static String commentedJson(JsonElement json, SchemaNode schema,
                                BiFunction<SchemaNode, String, SchemaNode> findField,
                                Function<SchemaNode, String> description) {
        return render(json, schema, 0, findField, description);
    }

    private static SchemaNode findField(SchemaNode schema, String name) {
        if (schema != null && schema.getChildList() != null) {
            for (SchemaNode field : schema.getChildList()) {
                if (field != null && name.equals(field.getName())) return field;
            }
        }
        return null;
    }

    private static String render(JsonElement element, SchemaNode schema, int level,
                                 BiFunction<SchemaNode, String, SchemaNode> findField,
                                 Function<SchemaNode, String> description) {
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            if (array.isEmpty()) {
                return "[]";
            }
            List<String> items = new ArrayList<>();
            SchemaNode child = schema;
            if (schema != null && schema.getChildList().size() == 1 && schema.getChildList().getFirst().isSyntheticContainerNode()) {
                child = schema.getChildList().getFirst();
            }
            for (JsonElement item : array) {
                items.add(indent(level + 1) + render(item, child, level + 1, findField, description));
            }
            return "[\n" + String.join(",\n", items) + "\n" + indent(level) + "]";
        }
        if (!element.isJsonObject()) {
            return GSON.toJson(element);
        }
        JsonObject object = element.getAsJsonObject();
        if (object.isEmpty()) {
            return "{}";
        }
        List<String> entries = new ArrayList<>();
        for (var entry : object.entrySet()) {
            SchemaNode field = findField.apply(schema, entry.getKey());
            StringBuilder line = new StringBuilder();
            String fieldIndent = indent(level + 1);
            if (field != null) {
                Json5ExampleRenderer.appendFieldComment(line, fieldIndent, description.apply(field));
            }
            line.append(fieldIndent).append(GSON.toJson(entry.getKey())).append(": ")
                    .append(render(entry.getValue(), field, level + 1, findField, description));
            entries.add(line.toString());
        }
        return "{\n" + String.join(",\n", entries) + "\n" + indent(level) + "}";
    }
    private static String indent(int level) { return "  ".repeat(level); }
}
