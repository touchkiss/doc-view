package com.liuzhihang.doc.view.integration.intellij.httpclient.spring;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;
import com.intellij.httpClient.http.request.psi.*;
import com.liuzhihang.doc.view.integration.intellij.httpclient.HttpJsonBodies;
import com.intellij.json.JsonFileType;
import com.intellij.json.psi.*;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtil;
import com.liuzhihang.doc.view.utils.ParamPsiUtils;
import com.liuzhihang.doc.view.utils.SpringPsiUtils;
import com.liuzhihang.doc.view.utils.RestRequestBuilder;
import com.liuzhihang.doc.view.config.Settings;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.integration.intellij.httpclient.core.JsonBodyNormalizer;
import com.liuzhihang.doc.view.render.Json5ExampleRenderer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

record GeneratedJson5Body(SchemaNode root, JsonElement example) {
    private record Insertion(int offset, String text) {}

    static boolean enabled(Project project) {
        return Settings.getInstance(project).isGeneratedRequestJson5();
    }

    static GeneratedJson5Body from(PsiParameter parameter) {
        PsiType type = parameter.getType();
        // A top-level JSON array carries the field descriptions of its element type.
        var visited = new java.util.HashSet<PsiType>();
        int arrayDepth = 0;
        while (visited.add(type)) {
            PsiType item = type instanceof PsiArrayType array ? array.getComponentType()
                    : PsiUtil.substituteTypeParameter(type, CommonClassNames.JAVA_UTIL_COLLECTION, 0, false);
            if (item == null || item.equals(type)) break;
            arrayDepth++;
            type = item;
        }
        SchemaNode schema = arrayDepth == 0 ? SpringPsiUtils.buildBody(parameter) : ParamPsiUtils.buildRespBody(type);
        String json = ParamPsiUtils.getRespBodyJson(type);
        JsonElement sample = json.isBlank() ? JsonNull.INSTANCE : JsonParser.parseString(json);
        for (int i = 0; i < arrayDepth && !sample.isJsonNull(); i++) {
            JsonArray array = new JsonArray();
            array.add(sample);
            sample = array;
        }
        return new GeneratedJson5Body(schema, sample);
    }

    void populate(List<? extends HttpRequest> requests, Editor editor) {
        var project = editor.getProject();
        if (project == null || !enabled(project)) return;
        var document = editor.getDocument();
        var manager = PsiDocumentManager.getInstance(project);
        manager.commitDocument(document);
        List<Insertion> insertions = new ArrayList<>();
        for (var request : requests) {
            if (!request.isValid() || !HttpJsonBodies.isSupported(request)
                    || !JsonBodyNormalizer.isJsonMediaType(request.getMimeType())) continue;
            var messages = ((HttpRequestMessagesGroup) request.getRequestBody()).getRequestMessageList();
            if (messages.size() != 1 || !(messages.getFirst() instanceof HttpMessageBody body)) continue;
            var range = body.getContentRange().shiftRight(body.getTextRange().getStartOffset());
            String text = document.getText(range);
            var json = (JsonFile) PsiFileFactory.getInstance(project).createFileFromText("body.json", JsonFileType.INSTANCE, text);
            if (!PsiTreeUtil.hasErrorElements(json)) {
                collect(json.getTopLevelValue(), root, example, text, range.getStartOffset(), insertions);
            }
        }
        insertions.sort(Comparator.comparingInt(Insertion::offset).reversed());
        for (var insertion : insertions) document.insertString(insertion.offset(), insertion.text());
        manager.commitDocument(document);
    }

    private static void collect(JsonValue value, SchemaNode schema, JsonElement sample, String text, int base, List<Insertion> insertions) {
        if (isEmptyContainerWithSample(value, sample)) {
            String rendered = RestRequestBuilder.commentedJson(sample.toString(), schema);
            int start = value.getTextRange().getStartOffset();
            int lineStart = text.lastIndexOf('\n', start - 1) + 1;
            String prefix = text.substring(lineStart, start);
            String indent = prefix.substring(0, prefix.length() - prefix.stripLeading().length());
            String interior = rendered.substring(1, rendered.length() - 1).replace("\n", "\n" + indent);
            insertions.add(new Insertion(base + start + 1, interior));
            return;
        }
        if (value instanceof com.intellij.json.psi.JsonArray array) {
            var children = schema.getChildList();
            var item = children.size() == 1 && children.getFirst().isSyntheticContainerNode() ? children.getFirst() : schema;
            JsonElement itemSample = sample instanceof JsonArray values && !values.isEmpty() ? values.get(0) : null;
            for (var element : array.getValueList()) collect(element, item, itemSample, text, base, insertions);
        } else if (value instanceof JsonObject object) {
            for (var property : object.getPropertyList()) {
                var field = findField(schema, property.getName());
                if (field == null) continue;
                if (field.getDesc() != null && !field.getDesc().isBlank()) {
                    int pos = property.getTextRange().getStartOffset();
                    String prefix = text.substring(text.lastIndexOf('\n', pos - 1) + 1, pos);
                    String indent = prefix.isBlank() ? prefix : "  ";
                    var lines = new StringBuilder();
                    Json5ExampleRenderer.appendFieldComment(lines, indent, field.getDesc());
                    // Insert before existing indentation when the property starts its own line.
                    if (prefix.isBlank()) {
                        insertions.add(new Insertion(base + pos - prefix.length(), lines.toString()));
                    } else {
                        insertions.add(new Insertion(base + pos, "\n" + lines + indent));
                    }
                }
                JsonElement fieldSample = sample instanceof com.google.gson.JsonObject fields ? fields.get(field.getName()) : null;
                collect(property.getValue(), field, fieldSample, text, base, insertions);
            }
        }
    }

    private static boolean isEmptyContainerWithSample(JsonValue value, JsonElement sample) {
        if (value instanceof JsonObject object && object.getPropertyList().isEmpty()) {
            return sample instanceof com.google.gson.JsonObject fields && !fields.isEmpty();
        }
        return value instanceof com.intellij.json.psi.JsonArray array && array.getValueList().isEmpty()
                && sample instanceof JsonArray values && !values.isEmpty();
    }

    private static SchemaNode findField(SchemaNode schema, String name) {
        for (var child : schema.getChildList()) {
            if (name.equals(child.getName())) return child;
        }
        // IDEA can use the Java property name when the Doc View naming rule uses snake_case.
        for (var child : schema.getChildList()) {
            if (child.getPsiElement() instanceof PsiNamedElement source && name.equals(source.getName())) return child;
        }
        return null;
    }
}
