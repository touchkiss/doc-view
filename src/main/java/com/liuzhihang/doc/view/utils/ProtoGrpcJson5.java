package com.liuzhihang.doc.view.utils;

import com.google.gson.JsonPrimitive;
import com.intellij.protobuf.lang.psi.PbEnumDefinition;
import com.intellij.protobuf.lang.psi.PbField;
import com.intellij.protobuf.lang.psi.PbMapField;
import com.intellij.protobuf.lang.psi.PbMessageType;
import com.intellij.protobuf.lang.psi.PbOneofDefinition;
import com.intellij.protobuf.lang.psi.PbServiceDefinition;
import com.intellij.protobuf.lang.psi.PbServiceMethod;
import com.intellij.protobuf.lang.psi.PbTypeName;
import com.intellij.protobuf.lang.util.BuiltInType;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import com.liuzhihang.doc.view.render.Json5ExampleRenderer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Builds a gRPC request example from Protocol Buffers PSI, including imported messages. */
public final class ProtoGrpcJson5 {
    private static final int MAX_MESSAGE_DEPTH = 10;

    private ProtoGrpcJson5() {}

    public static boolean isRpc(@Nullable PsiElement selection) {
        return findRpc(selection) != null;
    }

    @Nullable
    public static Request build(@Nullable PsiElement selection) {
        PbServiceMethod method = findRpc(selection);
        if (method == null || method.getName() == null) {
            return null;
        }
        PbServiceDefinition service = PsiTreeUtil.getParentOfType(method, PbServiceDefinition.class);
        if (service == null || service.getQualifiedName() == null) {
            return null;
        }
        var types = method.getServiceMethodTypeList();
        if (types.isEmpty() || !(resolve(types.getFirst().getMessageTypeName()) instanceof PbMessageType message)) {
            return null;
        }
        String name = service.getQualifiedName().toString();
        return new Request(name, method.getName(), ProtoComments.description(method), new Body().message(message, 0));
    }

    @Nullable
    private static PbServiceMethod findRpc(@Nullable PsiElement selection) {
        return PsiTreeUtil.getParentOfType(selection, PbServiceMethod.class, false);
    }

    @Nullable
    private static PsiElement resolve(@Nullable PbTypeName type) {
        var reference = type == null ? null : type.getEffectiveReference();
        return reference == null ? null : reference.resolve();
    }

    public record Request(String service, String method, String comment, String body) {}

    private static final class Body {
        private final Set<PbMessageType> active = new HashSet<>();

        private String message(PbMessageType message, int level) {
            var body = message.getBody();
            if (body == null || active.size() >= MAX_MESSAGE_DEPTH || !active.add(message)) {
                return "{}";
            }
            try {
                var properties = new ArrayList<String>();
                for (PsiElement child : body.getChildren()) {
                    if (child instanceof PbField field) {
                        append(properties, field, level + 1, true);
                    } else if (child instanceof PbOneofDefinition oneof && oneof.getBody() != null) {
                        var fields = oneof.getBody().getSimpleFieldList();
                        for (int i = 0; i < fields.size(); i++) {
                            // Null leaves the alternative unset while keeping its name and comment visible.
                            append(properties, fields.get(i), level + 1, i == 0);
                        }
                    }
                }
                return object(properties, level);
            } finally {
                active.remove(message);
            }
        }

        private void append(List<String> properties, PbField field, int level, boolean selected) {
            if (field.getName() == null) {
                return;
            }
            String value = "null";
            if (selected) {
                if (field instanceof PbMapField map) {
                    String key = mapKey(map.getKeyType());
                    value = object(List.of(indent(level + 1) + quote(key) + ": " + value(map.getValueType(), level + 1)), level);
                } else {
                    value = value(field.getTypeName(), level);
                    if (field.isRepeated()) {
                        value = "null".equals(value) ? "[]" : "[" + value + "]";
                    }
                }
            }
            String indent = indent(level);
            var property = new StringBuilder();
            Json5ExampleRenderer.appendFieldComment(property, indent, ProtoComments.description(field));
            property.append(indent).append(quote(field.getName())).append(": ").append(value);
            properties.add(property.toString());
        }

        private String value(@Nullable PbTypeName type, int level) {
            if (type == null) {
                return "null";
            }
            String name = type.getReferenceString();
            if (BuiltInType.getType(name) != null) {
                return ProtoGrpcUtils.getDefaultValueForType(name);
            }
            var target = resolve(type);
            if (target instanceof PbMessageType message) {
                String qualified = message.getQualifiedName() == null ? name : message.getQualifiedName().toString();
                if (ProtoJavaTypeMapper.wellKnownJavaType(qualified) != null
                        && !"google.protobuf.Empty".equals(qualified)) {
                    return "null";
                }
                return message(message, level);
            }
            if (target instanceof PbEnumDefinition enumeration && enumeration.getBody() != null) {
                var values = enumeration.getBody().getEnumValueList();
                if (!values.isEmpty() && values.getFirst().getName() != null) {
                    return quote(values.getFirst().getName());
                }
            }
            return "null";
        }

        private static String mapKey(@Nullable PbTypeName type) {
            return switch (type == null ? "" : type.getReferenceString()) {
                case "string" -> "key";
                case "bool" -> "false";
                default -> "0";
            };
        }

        private static String object(List<String> properties, int level) {
            return properties.isEmpty() ? "{}" : "{\n" + String.join(",\n", properties) + "\n" + indent(level) + "}";
        }

        private static String indent(int level) {
            return "  ".repeat(level);
        }

        private static String quote(String value) {
            return new JsonPrimitive(value).toString();
        }
    }
}
