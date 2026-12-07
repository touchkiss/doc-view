package com.liuzhihang.doc.view.utils;

import com.intellij.psi.CommonClassNames;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiClassType;
import com.intellij.psi.PsiModifierListOwner;
import com.intellij.psi.PsiPrimitiveType;
import com.intellij.psi.PsiRecordComponent;
import com.intellij.psi.PsiType;
import com.intellij.psi.util.InheritanceUtil;
import com.intellij.psi.util.PsiTypesUtil;
import com.intellij.psi.util.PsiUtil;
import com.liuzhihang.doc.view.constant.FieldTypeConstant;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.dto.JsonWireType;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The next object to expand in a DTO field tree, after materializing any container nodes. */
record DtoSchemaChild(PsiClass declaration, PsiClassType type, SchemaNode node, String identity, boolean proto) {

    @Nullable
    static DtoSchemaChild resolve(PsiModifierListOwner member, PsiType type, PsiClass declaration,
                                  SchemaNode node, String identity, boolean proto) {
        if (InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_COLLECTION)) {
            return collectionElement(member, type, node);
        }
        if (InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_MAP)) {
            return mapValue(member, type, node);
        }
        if (declaration == null || declaration.isEnum() || declaration.isInterface() || declaration.isAnnotationType()) {
            return null;
        }
        return new DtoSchemaChild(declaration, (PsiClassType) type, node, identity, proto);
    }

    @Nullable
    private static DtoSchemaChild collectionElement(PsiModifierListOwner member, PsiType collection, SchemaNode node) {
        node.setCollection(true);
        PsiType itemType = PsiUtil.extractIterableTypeParameter(collection, false);
        if (itemType == null) {
            return null;
        }
        PsiClass itemClass = PsiUtil.resolveClassInClassTypeOnly(itemType);
        if (itemClass == null) {
            return null;
        }
        if (itemType instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(itemType.getPresentableText())) {
            var wireType = JacksonPsiUtils.resolveContentUsing(member, itemType);
            if (wireType.isOverridden()) {
                applyCollectionContentOverride(node, wireType);
            } else {
                Object sample = itemType instanceof PsiPrimitiveType ? PsiTypesUtil.getDefaultValue(itemType)
                        : FieldTypeConstant.FIELD_TYPE.get(itemType.getPresentableText());
                node.setExample(String.valueOf(sample));
            }
            return null;
        }
        SchemaNode item = containerNode("element", itemClass, node);
        item.setCollection(true);
        return containerChild(member, itemType, itemClass, item);
    }

    @Nullable
    private static DtoSchemaChild mapValue(PsiModifierListOwner member, PsiType mapType, SchemaNode node) {
        PsiType keyType = PsiUtil.substituteTypeParameter(mapType, CommonClassNames.JAVA_UTIL_MAP, 0, false);
        if (keyType == null || !FieldTypeConstant.PACKAGE_TYPE_SET.contains(keyType.getPresentableText())) {
            return null;
        }
        PsiClass keyClass = PsiUtil.resolveClassInClassTypeOnly(keyType);
        if (keyClass == null) {
            return null;
        }
        containerNode("key", keyClass, node).setMap(true);
        PsiType valueType = PsiUtil.substituteTypeParameter(mapType, CommonClassNames.JAVA_UTIL_MAP, 1, false);
        if (DtoPropertyTypes.ignoreField(valueType)) {
            return null;
        }
        PsiClass valueClass = PsiUtil.resolveClassInClassTypeOnly(valueType);
        if (valueClass == null) {
            return null;
        }
        SchemaNode value = containerNode("value", valueClass, node);
        value.setMap(true);
        return containerChild(member, valueType, valueClass, value);
    }

    private static DtoSchemaChild containerChild(PsiModifierListOwner member, PsiType type, PsiClass declaration, SchemaNode node) {
        // Record components expand ordinary Java properties even for nested generated message types.
        boolean proto = !(member instanceof PsiRecordComponent) && ProtoUtils.isProto(type);
        return new DtoSchemaChild(declaration, (PsiClassType) type, node,
                DtoPropertyTypes.typeIdentity(type, declaration.getQualifiedName()), proto);
    }

    static void applyCollectionContentOverride(@NotNull SchemaNode body, @NotNull JsonWireType contentWireType) {
        if (!contentWireType.isOverridden()) {
            return;
        }

        String collectionType = StringUtils.defaultString(body.getType());
        int genericStart = collectionType.indexOf('<');
        int genericEnd = collectionType.lastIndexOf('>');
        if (genericStart >= 0 && genericEnd > genericStart) {
            body.setType(collectionType.substring(0, genericStart + 1)
                    + contentWireType.getJsonType()
                    + collectionType.substring(genericEnd));
        }

        String example = contentWireType.getExampleOverride() != null
                ? contentWireType.getExampleOverride() : "0";
        body.setExample(example);
    }

    private static SchemaNode containerNode(String name, PsiClass declaration, SchemaNode parent) {
        SchemaNode node = new SchemaNode();
        node.setRequired(true);
        node.setSyntheticContainerNode(true);
        node.setName(name);
        node.setPsiElement(declaration);
        node.setType(declaration.getName());
        node.setQualifiedNameForClassType(declaration.getQualifiedName());
        node.setDesc("");
        node.setParent(parent);
        parent.getChildList().add(node);
        return node;
    }
}
