package com.liuzhihang.doc.view.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiModifierListOwner;
import com.intellij.psi.PsiNamedElement;
import com.liuzhihang.doc.view.dto.SchemaNode;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.StringReader;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public final class ClipboardJson5 {
    private ClipboardJson5() {
    }

    @Nullable
    public static String convert(String input, Supplier<List<PsiClass>> sourceClasses) {
        JsonElement json = parse(input);
        var schemas = sourceClasses.get().stream().map(PojoUtils::buildBody).toList();
        var schema = selectSchema(json, schemas);
        return schema == null ? null : RestRequestBuilder.commentedJson(json, schema,
                ClipboardJson5::findField, ClipboardJson5::description);
    }

    private static JsonElement parse(String input) {
        try (var reader = new JsonReader(new StringReader(input))) {
            reader.setStrictness(Strictness.STRICT);
            var json = readValue(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new JsonParseException("Extra content");
            return json;
        } catch (IOException failure) {
            throw new JsonParseException(failure);
        }
    }

    // Check duplicates before constructing the tree so no clipboard value is silently discarded.
    private static JsonElement readValue(JsonReader reader) throws IOException {
        ProgressManager.checkCanceled();
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                var object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    if (object.has(name)) throw new JsonParseException("Duplicate field");
                    object.add(name, readValue(reader));
                }
                reader.endObject();
                yield object;
            }
            case BEGIN_ARRAY -> {
                var array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) array.add(readValue(reader));
                reader.endArray();
                yield array;
            }
            case STRING, NUMBER, BOOLEAN, NULL -> JsonParser.parseReader(reader);
            default -> throw new JsonParseException("Expected JSON value");
        };
    }

    private static SchemaNode selectSchema(JsonElement json, List<SchemaNode> schemas) {
        if (schemas.size() == 1) return schemas.getFirst();
        Set<String> keys = new HashSet<>();
        collectRootKeys(json, keys);
        long best = 0;
        SchemaNode selected = null;
        for (var schema : schemas) {
            long matches = keys.stream().filter(key -> findField(schema, key) != null).count();
            if (matches > best) {
                best = matches;
                selected = schema;
            } else if (matches == best) {
                selected = null;
            }
        }
        return selected;
    }

    private static void collectRootKeys(JsonElement json, Set<String> keys) {
        if (json instanceof JsonObject object) keys.addAll(object.keySet());
        if (json instanceof JsonArray array) {
            for (var item : array) collectRootKeys(item, keys);
        }
    }

    private static SchemaNode findField(SchemaNode schema, String name) {
        if (schema == null) return null;
        for (var field : schema.getChildList()) {
            if (field.isSyntheticContainerNode()) {
                if (field.isMap() && "value".equals(field.getName())) return field;
            } else if (name.equals(field.getName())) {
                return field;
            }
        }
        SchemaNode match = null;
        for (var field : schema.getChildList()) {
            if (!field.isSyntheticContainerNode() && matchesSourceName(field, name)) {
                if (match != null) return null;
                match = field;
            }
        }
        return match;
    }

    private static boolean matchesSourceName(SchemaNode field, String name) {
        if (field.getPsiElement() instanceof PsiModifierListOwner member
                && name.equals(JacksonPropertyProjection.explicitName(member, null))) {
            return true;
        }
        if (!(field.getPsiElement() instanceof PsiNamedElement member) || member.getName() == null) return false;
        String sourceName = member.getName();
        if (name.equals(sourceName) || name.equals(DocViewUtils.camelToSnake(sourceName))) return true;
        if (member.getContainingFile() == null || !Boolean.TRUE.equals(member.getContainingFile().getUserData(ProtoUtils.PROTO_SYNTHETIC))) {
            return false;
        }
        String pascal = DocViewUtils.snakeToPascal(sourceName);
        return !pascal.isEmpty() && name.equals(Character.toLowerCase(pascal.charAt(0)) + pascal.substring(1));
    }

    private static String description(SchemaNode field) {
        String source = field.getDescription().sourceComment();
        return source == null || source.isBlank() ? field.getDesc() : source;
    }
}
