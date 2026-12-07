package com.liuzhihang.doc.view.utils;

import com.intellij.openapi.progress.ProgressManager;
import com.intellij.psi.*;
import com.intellij.psi.util.InheritanceUtil;
import com.intellij.psi.util.PsiTypesUtil;
import com.intellij.psi.util.PsiUtil;
import com.liuzhihang.doc.view.constant.FieldTypeConstant;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.dto.DocDescription;
import com.liuzhihang.doc.view.dto.DocDescription.Source;
import com.liuzhihang.doc.view.dto.JsonWireType;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Stream;

import static com.liuzhihang.doc.view.utils.DtoPropertyTypes.*;


/**
 * 参数处理工具
 *
 * @author liuzhihang
 * @date 2020/11/17 15:15
 */
public class ParamPsiUtils {

    public static final int DEFAULT_MAX_SCHEMA_DEPTH = 8;

    /**
     * 生成 body
     *
     * @param parentClass     父类
     * @param field           字段
     * @param genericsMap     key 是泛型 value 是对应的类型
     * @param parent          父字段
     * @param parentChildPair 父子对
     * @param parentIsProto   parent 是 proto
     */
    public static void buildBodyParam(PsiClass parentClass, PsiField field, Map<String, PsiType> genericsMap, SchemaNode parent, Map<String, Boolean> parentChildPair, boolean parentIsProto) {
        buildBodyParam(parentClass, field, genericsMap, parent, parentChildPair, parentIsProto,
                DtoParsingContext.root(DEFAULT_MAX_SCHEMA_DEPTH));
    }

    public static void buildBodyParam(PsiField field, Map<String, PsiType> genericsMap, SchemaNode parent,
                                      Map<String, Boolean> parentChildPair) {
        PsiClass owner = field.getContainingClass();
        buildBodyParam(owner, field, genericsMap, parent, parentChildPair,
                owner != null && ProtoUtils.isProto(PsiTypesUtil.getClassType(owner)));
    }

    public static void buildBodyParam(PsiField field, Map<String, PsiType> genericsMap, SchemaNode parent,
                                      Map<String, Boolean> parentChildPair, DtoParsingContext context) {
        PsiClass owner = field.getContainingClass();
        buildBodyParam(owner, field, genericsMap, parent, parentChildPair,
                owner != null && ProtoUtils.isProto(PsiTypesUtil.getClassType(owner)), context);
    }

    private static void buildBodyParam(PsiClass parentClass, PsiField field, Map<String, PsiType> genericsMap,
                                       SchemaNode parent, Map<String, Boolean> parentChildPair, boolean parentIsProto,
                                       DtoParsingContext context) {
        JacksonPropertyProjection projection = parentClass == null ? null : new JacksonPropertyProjection(parentClass, parentIsProto);
        if (projection != null && !projection.includes(field, projection.name(field, parentIsProto))) {
            return;
        }
        buildBodyProperty(parentClass, field, genericsMap, parent, parentChildPair, parentIsProto, context, projection);
    }

    private static void buildBodyProperty(PsiClass parentClass, PsiDocCommentOwner member, Map<String, PsiType> genericsMap,
                                          SchemaNode parent, Map<String, Boolean> parentChildPair, boolean parentIsProto,
                                          DtoParsingContext context, JacksonPropertyProjection projection) {
        ProgressManager.checkCanceled();
        PsiField field = member instanceof PsiField propertyField ? propertyField : null;
        PsiType declaredType = field != null ? field.getType() : ((PsiMethod) member).getReturnType();
        String fieldName = field != null
                ? (projection == null ? DocViewUtils.fieldName(field, parentIsProto) : projection.name(field, parentIsProto))
                : JacksonPropertyProjection.getterName((PsiMethod) member);

        // parentChildPair 语义：当前递归路径栈（而非"全局已访问集合"）
        // - 进入时入栈，退出时出栈（try-finally 保证）
        // - 仅防止同一条递归链上重复出现（如 A→B→A、List<A>→B→List<A>）
        // - 不同分支（A.c 和 B.c 都持有 C 类型字段）可以各自完整解析 C 的子字段
        String parentQName = (parentClass != null && parentClass.getQualifiedName() != null)
                ? parentClass.getQualifiedName() : "";
        String pair = parentQName + "_" + member.getName();
        if (parentChildPair.containsKey(pair)) {
            // 当前字段已在递归路径上，跳过以防循环
            return;
        }
        parentChildPair.put(pair, true);
        try {

            PsiType type = declaredType;
            boolean isProto = ProtoUtils.isProto(type);
            SchemaNode body = new SchemaNode();
            body.setRequired(field != null && DocViewUtils.isRequired(field));
            body.setName(fieldName);
            body.setPsiElement(member);
            PsiDocCommentOwner documentationMember = field == null ? member : DependencySourceComments.documentationField(field);
            body.setSince(CustomPsiCommentUtils.tagDocComment(documentationMember.getDocComment(), "since"));
            body.setVersion(CustomPsiCommentUtils.tagDocComment(documentationMember.getDocComment(), "version"));
            boolean parseProtoFieldDesc = false;
            boolean isProtoMap = false;
            if (parentIsProto) {
                // snake_case -> PascalCase
                String pascalCaseName = DocViewUtils.snakeToPascal(fieldName);
                boolean isProtoList = false;
                if (type.getCanonicalText().matches("com\\.google\\.protobuf\\..+List")) {
                    pascalCaseName += "List";
                    isProtoList = true;
                } else if (type.getCanonicalText().matches("com\\.google\\.protobuf\\.MapField.*")) {
                    pascalCaseName += "Map";
                    isProtoMap = true;
                }
                final String finalPascalCaseName = pascalCaseName;
                Optional<PsiMethod> psiMethod = Stream.of(parentClass.getMethods()).filter(m -> m.getName().equals("get" + finalPascalCaseName)).findFirst();
                if (psiMethod.isPresent()) {
                    PsiMethod method = psiMethod.get();
                    PsiType returnType = method.getReturnType();
                    String methodDesc = DocViewUtils.getMethodDesc(method);
                    if (isProtoList) {
                        body.setType(returnType.getPresentableText());
                        body.setCollection(true);
                    } else if (returnType instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(returnType.getPresentableText()) || isProtoMap) {
                        body.setType(returnType.getPresentableText());
                    } else {
                        PsiClass returnTypeClass = PsiUtil.resolveClassInType(returnType);
                        if (returnTypeClass != null) {
                            body.setType(returnTypeClass.getName());
                        }
                    }
                    body.setQualifiedNameForClassType("String".equals(body.getType()) ? "java.lang.String" : body.getType());
                    // Remove generated snippets and references from the getter description.
                    methodDesc = methodDesc
                            .replaceAll("<code>.*?</code>", "")
                            .replaceAll("</?pre>", "")
                            .replaceAll("(?i)(&#64;|@)see\\s*[\\w.#$()]*", "")
                            .trim();
                    // Resolve enum constraints from references in the generated getter.
                    var description = DocDescription.EMPTY.with(Source.PROTO_GETTER, methodDesc);
                    if (method.getDocComment() != null) {
                        description = description.with(Source.ENUM_REFERENCE,
                                CustomPsiCommentUtils.resolveEnumInfoFromSeeTag(method.getDocComment()));
                    }
                    body.setDescription(description);
                    parseProtoFieldDesc = true;
                }
            }
            // 剩下都是 PsiClass 类型处理
            PsiClass fieldClass = PsiUtil.resolveClassInClassTypeOnly(type);

            String qualifiedName = "";
            if (fieldClass == null && !parentIsProto && isProto) {
                return;
            }
            if (fieldClass != null) {
                qualifiedName = fieldClass.getQualifiedName();
            }
            if (!parseProtoFieldDesc) {
                body.setType(type.getPresentableText());
                if (field == null) {
                    String comment = CustomPsiCommentUtils.descriptionBody(member.getDocComment());
                    body.setDescription(DocDescription.local(comment, comment));
                } else {
                    body.setDescription(DocViewUtils.fieldDescription(field));
                }

                // 提前替换字段比如 T -> UserDTO   List<T> -> List<UserDTO>
                // 如果是泛型, 且泛型字段是当前字段, 将当前字段类型替换為泛型類型, 替換完之後重新設置 body 的 type
                type = projection == null ? replaceFieldType(genericsMap, type) : projection.memberType(member, type, genericsMap);
                JsonWireType wireType = JacksonPsiUtils.resolveJsonWireType(member, type);
                body.setType(wireType.isOverridden() ? wireType.getJsonType() : type.getPresentableText());
                qualifiedName = wireType.isOverridden() ? wireType.getJsonType() : type.getPresentableText();
                body.setQualifiedNameForClassType(qualifiedName);
                fieldClass = PsiUtil.resolveClassInType(type);
                if (wireType.isOverridden() && wireType.getExampleOverride() != null) {
                    body.setExample(wireType.getExampleOverride());
                }
            }
            body.setParent(parent);

            parent.getChildList().add(body);
            JsonWireType fieldWireType = JacksonPsiUtils.resolveJsonWireType(member, type);
            boolean omitNull = projection != null && projection.omitsNull(member);
            if (omitNull && JacksonPropertyProjection.hasNullInitializer(field)) {
                body.setOmitFromExample(true);
            }
            if (fieldWireType.isOverridden() && isJsonSimpleType(fieldWireType.getJsonType())) {
                if (fieldWireType.getExampleOverride() != null) {
                    body.setExample(fieldWireType.getExampleOverride());
                }
                return;
            }
            if (type instanceof PsiArrayType) {
                body.setCollection(true);
                while (type instanceof PsiArrayType arrayType) {
                    type = arrayType.getComponentType();
                }
                fieldClass = PsiUtil.resolveClassInType(type);
                qualifiedName = type.getCanonicalText();
                body.setQualifiedNameForClassType(qualifiedName);
                if (setScalarArrayItemExample(body, type)) {
                    return;
                }
            }
            if (type instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(type.getPresentableText())) {

                String example = field == null ? null : PsiConstantUtils.expressionText(field.getInitializer());
                if (omitNull && example == null) {
                    Object sample = type instanceof PsiPrimitiveType ? PsiTypesUtil.getDefaultValue(type)
                            : FieldTypeConstant.FIELD_TYPE.get(type.getPresentableText());
                    body.setOmitFromExample(sample == null);
                    example = sample == null ? null : String.valueOf(sample);
                }
                if (example != null && !body.isOmitFromExample()) {
                    body.setExample(example);
                }
                return;
            }

            buildNestedProperties(member, type, qualifiedName, fieldClass, body, parentChildPair, context, isProto, isProtoMap);
        } finally {
            // 出栈：退出时从路径栈中移除，允许同类型字段在不同分支中各自被完整解析
            parentChildPair.remove(pair);
        }
    }

    /** Array examples hold an element sample, not a Java array initializer expression. */
    private static boolean setScalarArrayItemExample(SchemaNode body, PsiType itemType) {
        if (!(itemType instanceof PsiPrimitiveType) && !FieldTypeConstant.FIELD_TYPE.containsKey(itemType.getPresentableText())) {
            return false;
        }
        Object sample = itemType instanceof PsiPrimitiveType ? PsiTypesUtil.getDefaultValue(itemType)
                : FieldTypeConstant.FIELD_TYPE.get(itemType.getPresentableText());
        body.setExample(sample == null ? "null" : String.valueOf(sample));
        return true;
    }

    /** A container can add its synthetic element/key/value nodes even when recursion stops at this depth. */
    private static void buildNestedProperties(PsiModifierListOwner member, PsiType type, String qualifiedName,
                                              PsiClass fieldClass, SchemaNode body, Map<String, Boolean> parentChildPair,
                                              DtoParsingContext context, boolean proto, boolean protoMap) {
        if (StringUtils.isBlank(qualifiedName) || checkLinkedListHasTypeClass(body, qualifiedName, type)) {
            return;
        }
        String identity = typeIdentity(type, qualifiedName);
        if (context.isDepthLimitReached() || context.hasVisited(identity)) {
            return;
        }

        DtoSchemaChild child = DtoSchemaChild.resolve(member, type, fieldClass, body, identity, proto);
        if (child == null || context.hasVisited(child.identity())) {
            return;
        }
        DtoParsingContext childContext = context.descend(child.identity());
        if (childContext.isDepthLimitReached() || protoMap) {
            return;
        }
        buildBodyProperties(child.declaration(), CustomPsiUtils.getGenericsMap(child.type()), child.node(),
                parentChildPair, child.proto(), childContext);
    }

    /**
     * 检查从当前节点到根节点的链表上是否存在当前类型的节点, 存在则说明递归了
     *
     * @param body
     * @param qualifiedName
     * @return
     */
    public static boolean checkLinkedListHasTypeClass(@NotNull SchemaNode body, @NotNull String qualifiedName) {

        SchemaNode temp = body.getParent();

        while (temp != null) {
            if (qualifiedName.equals(temp.getQualifiedNameForClassType())) {
                return true;
            }
            temp = temp.getParent();
        }

        return false;

    }

    /**
     * 检查从当前节点到根节点的链表上是否存在当前类型的节点, 存在则说明递归了
     * <p>
     * 排除多个List，Map类型只能递归到第一个集合
     * eg:
     * class A {
     * List<B> bs;
     * public static class B {
     * String b1;
     * String b2
     * List<C> cs;
     * }
     * <p>
     * public static class C {
     * String c1;
     * String c2
     * }
     * }
     * <p>
     * 只能展示 B 类型的字段，C 类型的字段不展示
     *
     * @param body
     * @param qualifiedName
     * @param type
     * @return
     */
    public static boolean checkLinkedListHasTypeClass(@NotNull SchemaNode body, @NotNull String qualifiedName, @NotNull PsiType type) {
        if (InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_COLLECTION) ||
                InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_MAP)) {
            return false;
        }

        return checkLinkedListHasTypeClass(body, qualifiedName);

    }

    public static Map<String, Object> getFieldsAndDefaultValue(PsiClass psiClass, Map<String, PsiType> genericMap,
                                                               LinkedList<String> qualifiedNameList) {
        return PsiJsonExamples.getFieldsAndDefaultValue(psiClass, genericMap, qualifiedNameList);
    }

    @NotNull
    public static Map<String, Object> getFieldsAndDefaultValue(PsiClass psiClass, Map<String, PsiType> genericMap) {
        return PsiJsonExamples.getFieldsAndDefaultValue(psiClass, genericMap);
    }

    public static Map<String, Object> getFieldsAndDefaultValueForRecord(@NotNull PsiClass psiClass,
                                                                        Map<String, PsiType> genericMap) {
        return PsiJsonExamples.getFieldsAndDefaultValueForRecord(psiClass, genericMap);
    }

    public static Map<String, Object> getFieldsAndDefaultValueForRecord(@NotNull PsiClass psiClass,
                                                                        Map<String, PsiType> genericMap,
                                                                        @NotNull LinkedList<String> qualifiedNameList) {
        return PsiJsonExamples.getFieldsAndDefaultValueForRecord(psiClass, genericMap, qualifiedNameList);
    }

    /**
     * 构造返回 body
     *
     * @param returnType 返回类型
     * @return 返回结果
     */
    @NotNull
    public static SchemaNode buildRespBody(PsiType returnType) {
        SchemaNode root = new SchemaNode();

        if (returnType instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(returnType.getPresentableText())) {
            SchemaNode body = new SchemaNode();
            body.setRequired(false);
            body.setName(null);
            body.setType(returnType.getPresentableText());
            body.setParent(root);
            root.getChildList().add(body);
            return root;
        }
        boolean isProto = ProtoUtils.isProto(returnType);

        if (returnType instanceof PsiClassType psiClassType) {
            PsiClass psiClass = PsiUtil.resolveClassInType(returnType);
            if (psiClass != null) {
                root.setQualifiedNameForClassType(psiClass.getQualifiedName());

                // Map 类型处理
                if (InheritanceUtil.isInheritor(psiClass, CommonClassNames.JAVA_UTIL_COLLECTION)) {
                    SchemaNode collectionBody = new SchemaNode();
                    collectionBody.setRequired(true);
                    collectionBody.setName("");
                    collectionBody.setPsiElement(psiClass);
                    collectionBody.setType(returnType.getPresentableText());
                    collectionBody.setDesc("");
                    collectionBody.setParent(root);
                    root.getChildList().add(collectionBody);
                    PsiType[] parameters = psiClassType.getParameters();
                    if (parameters.length != 0) {
                        PsiType psiType = parameters[0];

                        if (psiType instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(psiType.getPresentableText())) {
                            return root;
                        }
                        // 泛型是类
                        PsiClass genericsPsiClass = PsiUtil.resolveClassInClassTypeOnly(psiType);
                        if (genericsPsiClass != null) {
                            Map<String, PsiType> elementGenerics = psiType instanceof PsiClassType classType
                                    ? CustomPsiUtils.getGenericsMap(classType) : null;
                            buildBodyList(genericsPsiClass, elementGenerics, collectionBody, isProto);
                        }
                    }
                } else {
                    // 返回值可能是带泛型的, psiClassType.getParameters() 获取到的
                    Map<String, PsiType> genericMap = CustomPsiUtils.getGenericsMap(psiClassType);
                    buildBodyList(psiClass, genericMap, root, isProto);
                }
            }
        }
        return root;
    }

    public static void buildBodyList(@NotNull PsiClass psiClass, Map<String, PsiType> genericMap, SchemaNode parent) {
        buildBodyList(psiClass, genericMap, parent, ProtoUtils.isProto(PsiTypesUtil.getClassType(psiClass)));
    }

    public static void buildBodyList(@NotNull PsiClass psiClass, Map<String, PsiType> genericMap, SchemaNode parent, boolean isProto) {
        buildBodyList(psiClass, genericMap, parent, isProto, DtoParsingContext.root(DEFAULT_MAX_SCHEMA_DEPTH));
    }

    public static void buildBodyList(@NotNull PsiClass psiClass, Map<String, PsiType> genericMap, SchemaNode parent,
                                     DtoParsingContext context) {
        buildBodyList(psiClass, genericMap, parent, ProtoUtils.isProto(PsiTypesUtil.getClassType(psiClass)), context);
    }

    private static void buildBodyList(@NotNull PsiClass psiClass, Map<String, PsiType> genericMap, SchemaNode parent,
                                      boolean isProto, DtoParsingContext context) {
        buildBodyProperties(psiClass, genericMap, parent, new HashMap<>(), isProto, context);
    }

    private static void buildBodyProperties(PsiClass psiClass, Map<String, PsiType> generics, SchemaNode parent,
                                            Map<String, Boolean> parentChildPair, boolean proto, DtoParsingContext context) {
        ProgressManager.checkCanceled();
        JacksonPropertyProjection projection = new JacksonPropertyProjection(psiClass, proto);
        if (psiClass.isRecord()) {
            for (PsiRecordComponent component : psiClass.getRecordComponents()) {
                ProgressManager.checkCanceled();
                buildBodyParamFromComponent(psiClass, component, generics, parent, parentChildPair, context);
            }
            return;
        }
        for (PsiDocCommentOwner member : projection.members(proto)) {
            buildBodyProperty(psiClass, member, generics, parent, parentChildPair, proto, context, projection);
        }
    }

    public static void buildBodyParamFromComponent(@NotNull PsiClass parentClass, @NotNull PsiRecordComponent component,
                                                   Map<String, PsiType> genericsMap, @NotNull SchemaNode parent,
                                                   @NotNull Map<String, Boolean> parentChildPair) {
        buildBodyParamFromComponent(parentClass, component, genericsMap, parent, parentChildPair,
                DtoParsingContext.root(DEFAULT_MAX_SCHEMA_DEPTH));
    }

    private static void buildBodyParamFromComponent(@NotNull PsiClass parentClass, @NotNull PsiRecordComponent component,
                                                    Map<String, PsiType> genericsMap, @NotNull SchemaNode parent,
                                                    @NotNull Map<String, Boolean> parentChildPair, DtoParsingContext context) {
        ProgressManager.checkCanceled();
        JacksonPropertyProjection projection = new JacksonPropertyProjection(parentClass, false);
        String name = projection.name(component);
        if (!projection.includes(component, name)) {
            return;
        }
        String parentQName = parentClass.getQualifiedName() != null ? parentClass.getQualifiedName() : "";
        String pair = parentQName + "_" + component.getName();
        if (parentChildPair.containsKey(pair)) {
            return;
        }
        parentChildPair.put(pair, true);
        try {
            PsiType type = component.getType();
            SchemaNode body = new SchemaNode();
            body.setRequired(DocViewUtils.isRequired(component));
            body.setName(name);
            body.setPsiElement(component);
            body.setDescription(DocViewUtils.fieldDescription(component));
            PsiField recordField = parentClass.findFieldByName(component.getName(), false);
            if (recordField != null) {
                body.setSince(CustomPsiCommentUtils.tagDocComment(recordField.getDocComment(), "since"));
                body.setVersion(CustomPsiCommentUtils.tagDocComment(recordField.getDocComment(), "version"));
            }

            type = replaceFieldType(genericsMap, type);
            JsonWireType wireType = JacksonPsiUtils.resolveJsonWireType(component, type);
            body.setType(wireType.isOverridden() ? wireType.getJsonType() : type.getPresentableText());
            String qualifiedName = wireType.isOverridden() ? wireType.getJsonType() : type.getPresentableText();
            body.setQualifiedNameForClassType(qualifiedName);
            PsiClass fieldClass = PsiUtil.resolveClassInType(type);
            if (wireType.isOverridden() && wireType.getExampleOverride() != null) {
                body.setExample(wireType.getExampleOverride());
            }

            body.setParent(parent);
            parent.getChildList().add(body);

            JsonWireType componentWireType = JacksonPsiUtils.resolveJsonWireType(component, type);
            if (componentWireType.isOverridden() && isJsonSimpleType(componentWireType.getJsonType())) {
                if (componentWireType.getExampleOverride() != null) {
                    body.setExample(componentWireType.getExampleOverride());
                }
                return;
            }

            if (type instanceof PsiArrayType) {
                body.setCollection(true);
                while (type instanceof PsiArrayType arrayType) {
                    type = arrayType.getComponentType();
                }
                fieldClass = PsiUtil.resolveClassInType(type);
                qualifiedName = type.getCanonicalText();
                body.setQualifiedNameForClassType(qualifiedName);
                if (setScalarArrayItemExample(body, type)) {
                    return;
                }
            }
            if (type instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(type.getPresentableText())) {
                if (projection.omitsNull(component)) {
                    Object sample = type instanceof PsiPrimitiveType ? PsiTypesUtil.getDefaultValue(type)
                            : FieldTypeConstant.FIELD_TYPE.get(type.getPresentableText());
                    body.setOmitFromExample(sample == null);
                    body.setExample(sample == null ? null : String.valueOf(sample));
                }
                return;
            }

            buildNestedProperties(component, type, qualifiedName, fieldClass, body, parentChildPair, context, false, false);
        } finally {
            parentChildPair.remove(pair);
        }
    }


    @NotNull
    public static String getRespBodyJson(PsiType returnType) {
        return PsiJsonExamples.getRespBodyJson(returnType);
    }

    public static final class DtoParsingContext {
        private final int maxDepth;
        private final int depth;
        private final Set<String> visitedTypes;

        private DtoParsingContext(int maxDepth, int depth, Set<String> visitedTypes) {
            this.maxDepth = maxDepth;
            this.depth = depth;
            this.visitedTypes = visitedTypes;
        }

        public static DtoParsingContext root(int maxDepth) {
            return new DtoParsingContext(maxDepth, 0, new LinkedHashSet<>());
        }

        public boolean isDepthLimitReached() {
            return depth >= maxDepth;
        }

        public boolean hasVisited(@NotNull String typeIdentity) {
            return visitedTypes.contains(typeIdentity);
        }

        public DtoParsingContext descend(@NotNull String typeIdentity) {
            Set<String> childVisitedTypes = new LinkedHashSet<>(visitedTypes);
            childVisitedTypes.add(typeIdentity);
            return new DtoParsingContext(maxDepth, depth + 1, childVisitedTypes);
        }
    }

}
