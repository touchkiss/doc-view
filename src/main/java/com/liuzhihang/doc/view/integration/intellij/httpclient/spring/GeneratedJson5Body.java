package com.liuzhihang.doc.view.integration.intellij.httpclient.spring;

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
import com.liuzhihang.doc.view.config.Settings;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.integration.intellij.httpclient.core.JsonBodyNormalizer;
import com.liuzhihang.doc.view.render.Json5ExampleRenderer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class GeneratedJson5Body {
    private record Insertion(int offset, String text) {}

    private GeneratedJson5Body() {}

    static boolean enabled(Project project) {
        return Settings.getInstance(project).isGeneratedRequestJson5();
    }

    static SchemaNode schema(PsiParameter parameter) {
        PsiType type = parameter.getType();
        // A top-level JSON array carries the field descriptions of its element type.
        var visited = new java.util.HashSet<PsiType>();
        while (visited.add(type)) {
            PsiType item = type instanceof PsiArrayType array ? array.getComponentType()
                    : PsiUtil.substituteTypeParameter(type, CommonClassNames.JAVA_UTIL_COLLECTION, 0, false);
            if (item == null || item.equals(type)) break;
            type = item;
        }
        return type.equals(parameter.getType()) ? SpringPsiUtils.buildBody(parameter) : ParamPsiUtils.buildRespBody(type);
    }

    static void annotate(List<? extends HttpRequest> requests, Editor editor, SchemaNode schema) {
        var project = editor.getProject();
        if (project == null || !enabled(project)) return;
        var document = editor.getDocument();
        var manager = PsiDocumentManager.getInstance(project);
        manager.commitDocument(document);
        List<Insertion> comments = new ArrayList<>();
        for (var request : requests) {
            if (!request.isValid() || !HttpJsonBodies.isSupported(request)
                    || !JsonBodyNormalizer.isJsonMediaType(request.getMimeType())) continue;
            var messages = ((HttpRequestMessagesGroup) request.getRequestBody()).getRequestMessageList();
            if (messages.size() != 1 || !(messages.getFirst() instanceof HttpMessageBody body)) continue;
            var range = body.getContentRange().shiftRight(body.getTextRange().getStartOffset());
            String text = document.getText(range);
            var json = (JsonFile) PsiFileFactory.getInstance(project).createFileFromText("body.json", JsonFileType.INSTANCE, text);
            if (!PsiTreeUtil.hasErrorElements(json)) {
                collect(json.getTopLevelValue(), schema, text, range.getStartOffset(), comments);
            }
        }
        comments.sort(Comparator.comparingInt(Insertion::offset).reversed());
        for (var comment : comments) document.insertString(comment.offset(), comment.text());
        manager.commitDocument(document);
    }

    private static void collect(JsonValue value, SchemaNode schema, String text, int base, List<Insertion> comments) {
        if (value instanceof JsonArray array) {
            var children = schema.getChildList();
            var item = children.size() == 1 && children.getFirst().isSyntheticContainerNode() ? children.getFirst() : schema;
            for (var element : array.getValueList()) collect(element, item, text, base, comments);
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
                        comments.add(new Insertion(base + pos - prefix.length(), lines.toString()));
                    } else {
                        comments.add(new Insertion(base + pos, "\n" + lines + indent));
                    }
                }
                collect(property.getValue(), field, text, base, comments);
            }
        }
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
