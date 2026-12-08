package com.liuzhihang.doc.view.utils;

import com.google.gson.*;
import com.liuzhihang.doc.view.dto.*;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import org.apache.commons.lang3.StringUtils;
import static com.liuzhihang.doc.view.utils.RequestExamplePath.encode;
import java.util.*;

/** Builds a Postman Collection v2.1 containing one HTTP request. */
public final class PostmanCollectionBuilder {
    private static final String CONTENT_TYPE = "Content-Type";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private PostmanCollectionBuilder() {}

    public static String build(CodeDocument doc) {
        if (doc == null || StringUtils.isBlank(doc.getMethod()) || StringUtils.isBlank(doc.getPath())) {
            return "";
        }
        String method = doc.getMethod().toUpperCase(Locale.ROOT);
        boolean bodyMethod = Set.of("POST", "PUT", "PATCH").contains(method);
        boolean json = doc.getContentType() == ContentTypeEnum.JSON;
        boolean multipart = doc.getContentType() == ContentTypeEnum.MULTIPART;
        var example = RequestExamplePath.resolve(doc);
        String path = example.path();
        List<RequestParameter> remaining = example.remaining();
        JsonObject root = new JsonObject();
        JsonObject info = new JsonObject();
        JsonObject item = new JsonObject();
        JsonObject request = new JsonObject();
        JsonObject url = new JsonObject();
        String name = StringUtils.defaultIfBlank(doc.getName(), method + " " + path);
        info.addProperty("name", name);
        info.addProperty("schema", "https://schema.getpostman.com/json/collection/v2.1.0/collection.json");
        root.add("info", info); item.addProperty("name", name); request.addProperty("method", method);
        if (StringUtils.isNotBlank(doc.getDesc())) {
            request.addProperty("description", doc.getDesc());
        }
        JsonArray headers = new JsonArray();
        boolean hasType = false;
        if (doc.getHeaderList() != null) {
            for (RequestHeader h : doc.getHeaderList()) {
                if (h == null || StringUtils.isBlank(h.getName())) {
                    continue;
                }
                if (multipart && CONTENT_TYPE.equalsIgnoreCase(h.getName())) {
                    continue;
                }
                JsonObject header = pair(h.getName(), h.getValue(), h.getDesc());
                headers.add(header);
                if (h.getName().equalsIgnoreCase(CONTENT_TYPE)) {
                    hasType = true;
                }
            }
        }
        if (multipart) {
            addMultipartBody(doc, request);
        } else {
            addBody(doc, remaining, bodyMethod, json, hasType, headers, request);
        }
        request.add("header", headers);
        String rawUrl = buildUrl(path, remaining, !bodyMethod || json || multipart, url);
        url.addProperty("raw", rawUrl); request.add("url", url); item.add("request", request);
        JsonArray items = new JsonArray(); items.add(item); root.add("item", items);
        return GSON.toJson(root);
    }
    private static void addBody(CodeDocument doc, List<RequestParameter> remaining, boolean bodyMethod, boolean json,
                                boolean hasType, JsonArray headers, JsonObject request) {
        if (!bodyMethod) {
            return;
        }
        if (json && StringUtils.isNotBlank(doc.getReqBodyExample())) {
            JsonObject body = new JsonObject();
            JsonObject options = new JsonObject();
            JsonObject raw = new JsonObject();
            body.addProperty("mode", "raw");
            body.addProperty("raw", RestRequestBuilder.commentedJson(doc.getReqBodyExample(), doc.getReqBody()));
            raw.addProperty("language", "json"); options.add("raw", raw); body.add("options", options); request.add("body", body);
            if (!hasType) {
                headers.add(pair(CONTENT_TYPE, "application/json", null));
            }
        } else if (!json && (!remaining.isEmpty() || StringUtils.isNotBlank(doc.getReqFormExample()))) {
            addFormBody(doc, remaining, hasType, headers, request);
        }
    }

    private static void addFormBody(CodeDocument doc, List<RequestParameter> remaining, boolean hasType,
                                    JsonArray headers, JsonObject request) {
        JsonObject body = new JsonObject();
        JsonArray fields = new JsonArray();
        for (RequestParameter p : remaining) {
            fields.add(pair(p.getName(), p.getExample(), p.getDesc()));
        }
        if (remaining.isEmpty()) {
            for (String part : doc.getReqFormExample().split("&")) {
                String[] keyValue = part.split("=", 2);
                if (!keyValue[0].isBlank()) {
                    fields.add(pair(keyValue[0], keyValue.length > 1 ? keyValue[1] : "", null));
                }
            }
        }
        body.addProperty("mode", "urlencoded"); body.add("urlencoded", fields); request.add("body", body);
        if (!hasType) {
            headers.add(pair(CONTENT_TYPE, "application/x-www-form-urlencoded", null));
        }
    }

    private static void addMultipartBody(CodeDocument doc, JsonObject request) {
        JsonArray fields = new JsonArray();
        for (MultipartPart part : doc.getMultipartParts()) {
            var schema = part.schema();
            JsonObject field = pair(schema.getName(), schema.getExample(), schema.getDesc());
            field.addProperty("type", part.file() ? "file" : "text");
            field.addProperty("contentType", part.contentType());
            if (part.file()) {
                field.remove("value");
                field.addProperty("src", schema.getExample());
            }
            fields.add(field);
        }
        JsonObject body = new JsonObject();
        body.addProperty("mode", "formdata");
        body.add("formdata", fields);
        request.add("body", body);
    }

    private static String buildUrl(String path, List<RequestParameter> remaining, boolean queryOnUrl, JsonObject url) {
        StringBuilder rawUrl = new StringBuilder("{{host}}").append(path);
        if (queryOnUrl && !remaining.isEmpty()) {
            JsonArray query = new JsonArray();
            boolean first = !path.contains("?");
            for (RequestParameter p : remaining) {
                query.add(pair(p.getName(), p.getExample(), p.getDesc()));
                rawUrl.append(first ? '?' : '&').append(encode(p.getName())).append('=').append(encode(StringUtils.defaultString(p.getExample()))); first = false;
            }
            url.add("query", query);
        }
        return rawUrl.toString();
    }

    private static JsonObject pair(String key, String value, String desc) {
        JsonObject object = new JsonObject(); object.addProperty("key", key); object.addProperty("value", StringUtils.defaultString(value));
        if (StringUtils.isNotBlank(desc)) {
            object.addProperty("description", desc);
        }
        return object;
    }
}
