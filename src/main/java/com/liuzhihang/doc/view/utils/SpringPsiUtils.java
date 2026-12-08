package com.liuzhihang.doc.view.utils;

import com.intellij.codeInsight.AnnotationUtil;
import com.intellij.lang.jvm.annotation.JvmAnnotationAttribute;
import com.intellij.lang.jvm.annotation.JvmAnnotationConstantValue;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.psi.*;
import com.intellij.psi.javadoc.PsiDocComment;
import com.intellij.psi.util.InheritanceUtil;
import com.intellij.psi.util.PsiTypesUtil;
import com.intellij.psi.util.PsiUtil;
import com.liuzhihang.doc.view.service.spring.SpringEndpoints;
import com.liuzhihang.doc.view.config.Settings;
import com.liuzhihang.doc.view.constant.FieldTypeConstant;
import com.liuzhihang.doc.view.constant.SpringConstant;
import com.liuzhihang.doc.view.constant.ValidationConstant;
import com.liuzhihang.doc.view.constant.SwaggerConstant;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.dto.DocDescription;
import com.liuzhihang.doc.view.dto.DocDescription.Source;
import com.liuzhihang.doc.view.dto.RequestHeader;
import com.liuzhihang.doc.view.dto.JsonWireType;
import com.liuzhihang.doc.view.dto.MultipartPart;
import com.liuzhihang.doc.view.dto.RequestParameter;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

import static com.liuzhihang.doc.view.constant.MethodConstant.GET;

/**
 * Spring 相关操作工具类
 *
 * @author liuzhihang
 * @date 2020/3/4 19:45
 */
public class SpringPsiUtils extends ParamPsiUtils {
    private static final String ANNOTATION_DEFAULT_VALUE = "defaultValue";

    private static final String ANNOTATION_EXAMPLE = "example";

    private static final String ANNOTATION_VALUE = "value";


    private static final String SPRING_DEFAULT_VALUE_SENTINEL = "\n\t\t\n\t\t\n\uE000\uE001\uE002\n\t\t\t\t\n";

    /** @deprecated Use {@link SpringEndpoints#isController}. */
    @Deprecated
    public static boolean isSpringClass(@NotNull PsiClass psiClass) {
        return SpringEndpoints.isController(psiClass);
    }

    /** @deprecated Use {@link SpringEndpoints#isHandler}. */
    @Deprecated
    public static boolean isSpringMethod(@NotNull PsiMethod psiMethod) {
        return SpringEndpoints.isHandler(psiMethod);
    }

    /** @deprecated Use {@link SpringEndpoints#findControllers}. */
    @Deprecated
    public static List<PsiClass> findDocViewFromModule(Module module) {
        return SpringEndpoints.findControllers(module);
    }

    /** @deprecated Use {@link SpringEndpoints#httpMethod}. */
    @Deprecated
    @NotNull
    public static String method(PsiMethod psiMethod) {
        return SpringEndpoints.httpMethod(psiMethod);
    }

    /** @deprecated Use {@link SpringEndpoints#path}. */
    @Deprecated
    @NotNull
    public static String path(PsiClass psiClass, @NotNull PsiMethod psiMethod) {
        return SpringEndpoints.path(psiClass, psiMethod);
    }

    /** @deprecated Use {@link SpringEndpoints#classPath}. */
    @Deprecated
    @NotNull
    public static String classPath(PsiClass psiClass) {
        return SpringEndpoints.classPath(psiClass);
    }

    /** @deprecated Use {@link SpringEndpoints#methodPath}. */
    @Deprecated
    public static String methodPath(PsiMethod psiMethod) {
        return SpringEndpoints.methodPath(psiMethod);
    }

    /**
     * 获取当前方法的 Context-Type
     *
     * @param psiMethod 方法
     * @return Context-Type
     */
    public static ContentTypeEnum contentType(@NotNull PsiMethod psiMethod) {
        for (PsiParameter parameter : psiMethod.getParameterList().getParameters()) {
            ProgressManager.checkCanceled();
            if (parameter.hasAnnotation(SpringConstant.REQUEST_PART) && !DocViewUtils.isExcludeParameter(parameter)) {
                return ContentTypeEnum.MULTIPART;
            }
        }
        return requestBodyParam(psiMethod) == null ? ContentTypeEnum.FORM : ContentTypeEnum.JSON;
    }

    /**
     * 获取被 RequestBody 注解修饰的参数, 只需要获取第一个即可, 因为多个不会生效.
     *
     * @param psiMethod 方法
     * @return 被 @RequestBody 修饰的参数
     */
    @Nullable
    public static PsiParameter requestBodyParam(@NotNull PsiMethod psiMethod) {
        PsiParameter[] parameters = psiMethod.getParameterList().getParameters();

        for (PsiParameter parameter : parameters) {
            ProgressManager.checkCanceled();

            // 通用排除字段
            if (DocViewUtils.isExcludeParameter(parameter)) {
                continue;
            }

            if (AnnotationUtil.isAnnotated(parameter, SpringConstant.REQUEST_BODY, 0)) {
                return parameter;
            }
        }
        return null;
    }

    /**
     * 构建 Header
     *
     * @param psiMethod
     * @return
     */
    @NotNull
    public static List<RequestHeader> buildHeader(@NotNull PsiMethod psiMethod) {
        return buildHeader(psiMethod, contentType(psiMethod));
    }

    @NotNull
    public static List<RequestHeader> buildHeader(@NotNull PsiMethod psiMethod, @NotNull ContentTypeEnum contentType) {
        List<RequestHeader> list = new ArrayList<>();

        // 先设置 header 中的 contentType
        RequestHeader contentTypeHeader = new RequestHeader();
        contentTypeHeader.setRequired(true);
        contentTypeHeader.setName(contentType.getKey());
        contentTypeHeader.setValue(contentType.getValue());
        list.add(contentTypeHeader);

        // 判断有无 @Header 注解的参数
        PsiParameter[] parameters = psiMethod.getParameterList().getParameters();

        for (PsiParameter parameter : parameters) {
            ProgressManager.checkCanceled();

            if (!AnnotationUtil.isAnnotated(parameter, SpringConstant.REQUEST_HEADER, 0)) {
                continue;
            }

            PsiAnnotation requestHeader = AnnotationUtil.findAnnotation(parameter, SpringConstant.REQUEST_HEADER);
            RequestHeader header = new RequestHeader();
            header.setPsiElement(parameter);
            header.setRequired(isParameterRequired(parameter));
            header.setName(parameterName(parameter));
            var description = parameterDescription(psiMethod, parameter, true);
            String example = parameterMetadata(parameter, ANNOTATION_EXAMPLE);
            String defaultValue = springDefaultValue(requestHeader);
            if (defaultValue != null) {
                example = defaultValue;
                description = description.with(Source.SPRING_DEFAULT, "默认值:" + defaultValue + ";", false);
            }
            header.setDescription(description);
            header.setValue(example);
            list.add(header);
        }
        appendCookieHeader(psiMethod, list);
        return list;
    }

    private static void appendCookieHeader(PsiMethod method, List<RequestHeader> headers) {
        List<String> values = new ArrayList<>();
        List<String> descriptions = new ArrayList<>();
        boolean required = false;
        for (PsiParameter parameter : method.getParameterList().getParameters()) {
            ProgressManager.checkCanceled();
            PsiAnnotation binding = parameter.getAnnotation(SpringConstant.COOKIE_VALUE);
            if (binding == null || DocViewUtils.isExcludeParameter(parameter)) {
                continue;
            }
            String name = parameterName(parameter);
            boolean cookieRequired = isParameterRequired(parameter);
            String defaultValue = springDefaultValue(binding);
            String example = defaultValue != null ? defaultValue : parameterMetadata(parameter, ANNOTATION_EXAMPLE);
            values.add(name + "=" + StringUtils.defaultString(example));
            String description = parameterDescription(method, parameter, true).render();
            String detail = name + (cookieRequired ? " (required)" : " (optional)");
            if (defaultValue != null) {
                detail += ", default: " + defaultValue;
            }
            if (StringUtils.isNotBlank(description)) {
                detail += " — " + description;
            }
            descriptions.add(detail);
            required |= cookieRequired;
        }
        if (values.isEmpty()) {
            return;
        }
        RequestHeader header = headers.stream().filter(h -> "Cookie".equalsIgnoreCase(h.getName()))
                .findFirst().orElse(null);
        if (header == null) {
            header = new RequestHeader();
            header.setName("Cookie");
            headers.add(header);
        } else {
            if (StringUtils.isNotBlank(header.getValue())) {
                values.addFirst(header.getValue());
            }
            if (StringUtils.isNotBlank(header.getDesc())) {
                descriptions.addFirst(header.getDesc());
            }
        }
        header.setRequired(required || Boolean.TRUE.equals(header.getRequired()));
        header.setValue(String.join("; ", values));
        header.setDescription(header.getDescription().with(Source.GENERATED, String.join("; ", descriptions)));
    }

    public static List<MultipartPart> buildMultipartParts(PsiMethod method) {
        List<MultipartPart> parts = new ArrayList<>();
        for (PsiParameter parameter : method.getParameterList().getParameters()) {
            ProgressManager.checkCanceled();
            if (!parameter.hasAnnotation(SpringConstant.REQUEST_PART) || DocViewUtils.isExcludeParameter(parameter)) {
                continue;
            }
            PsiType type = parameter.getType();
            if (type instanceof PsiClassType optional && isOptional(optional) && optional.getParameterCount() == 1) {
                type = optional.getParameters()[0];
            }
            boolean file = isUploadType(type);
            boolean bytes = type instanceof PsiArrayType array && PsiTypes.byteType().equals(array.getComponentType());
            boolean text = type instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(type.getPresentableText());
            String contentType = file || bytes ? "application/octet-stream" : text ? "text/plain" : "application/json";
            SchemaNode schema = file || bytes || text ? new SchemaNode() : buildBody(parameter, type);
            schema.setPsiElement(parameter);
            schema.setName(parameterName(parameter));
            schema.setType(type.getPresentableText());
            schema.setRequired(isParameterRequired(parameter));
            schema.setDescription(parameterDescription(method, parameter, true));
            String example = parameterMetadata(parameter, ANNOTATION_EXAMPLE);
            if (example == null) {
                if (file || bytes) {
                    example = "./example.bin";
                } else if (text) {
                    Object sample = type instanceof PsiPrimitiveType
                            ? PsiTypesUtil.getDefaultValue(type) : FieldTypeConstant.FIELD_TYPE.get(type.getPresentableText());
                    example = Objects.toString(sample, "");
                } else {
                    example = multipartJsonExample(type);
                }
            }
            schema.setExample(example);
            parts.add(new MultipartPart(schema, contentType, file || bytes));
        }
        return parts;
    }

    private static String multipartJsonExample(PsiType type) {
        if (type instanceof PsiArrayType array) {
            String item = getRespBodyJson(array.getComponentType());
            return StringUtils.isBlank(item) ? "[]" : "[\n" + item + "\n]";
        }
        if (InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_MAP)) {
            return "{}";
        }
        return StringUtils.defaultIfBlank(getRespBodyJson(type), "{}");
    }

    private static boolean isUploadType(PsiType type) {
        if (type instanceof PsiArrayType array) {
            type = array.getComponentType();
        } else if (type instanceof PsiClassType classType && InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_COLLECTION)) {
            type = PsiUtil.extractIterableTypeParameter(classType, false);
        }
        return type != null && (InheritanceUtil.isInheritor(type, "org.springframework.web.multipart.MultipartFile")
                || InheritanceUtil.isInheritor(type, "jakarta.servlet.http.Part")
                || InheritanceUtil.isInheritor(type, "javax.servlet.http.Part"));
    }

    private static boolean isOptional(PsiType type) {
        return type instanceof PsiClassType classType && classType.rawType().equalsToText("java.util.Optional");
    }

    /**
     * 构建请求 body
     *
     * @param parameter 请求参数
     * @return Body
     */
    @NotNull
    public static SchemaNode buildBody(@NotNull PsiParameter parameter) {
        return buildBody(parameter, parameter.getType());
    }

    private static SchemaNode buildBody(PsiParameter parameter, PsiType type) {
        SchemaNode root = new SchemaNode();
        // 基本类型
        if (type instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(type.getPresentableText())) {
            SchemaNode body = new SchemaNode();
            body.setPsiElement(parameter);
            PsiMethod method = parameter.getDeclarationScope() instanceof PsiMethod owner ? owner : null;
            body.setDescription(parameterDescription(method, parameter, false));
            body.setRequired(DocViewUtils.isRequired(parameter));
            body.setName(parameter.getName());
            body.setType(parameter.getType().getPresentableText());
            body.setParent(root);
            // 子集合只有一个
            root.getChildList().add(body);
            return root;
        }
        boolean isProto = ProtoUtils.isProto(type);

        // 对象类型：对对象进行解析
        PsiClass psiClass = PsiUtil.resolveClassInType(type);
        if (psiClass != null) {
            root.setQualifiedNameForClassType(psiClass.getQualifiedName());
            // 获取请求的参数中，是否存在泛型，将泛型与原始对象存储到 map 中
            PsiClassType psiClassType = (PsiClassType) type;
            Map<String, PsiType> genericsMap = CustomPsiUtils.getGenericsMap(psiClassType);
            if (psiClass.isRecord()) {
                for (PsiRecordComponent component : psiClass.getRecordComponents()) {
                    ProgressManager.checkCanceled();
                ParamPsiUtils.buildBodyParamFromComponent(psiClass, component, genericsMap, root, new HashMap<>());
                }
            } else {
                for (PsiField field : psiClass.getAllFields()) {
                    ProgressManager.checkCanceled();
                // 通用排除字段
                    if (DocViewUtils.isExcludeField(field, isProto)) {
                        continue;
                    }
                    // 增加 genericsMap 参数传入，用于将泛型 T 替换为原始对象
                    ParamPsiUtils.buildBodyParam(psiClass, field, genericsMap, root, new HashMap<>(), isProto);
                }
            }
        }
        return root;
    }

    /**
     * 请求对象的 Json 格式
     *
     * @param parameter 参数
     * @return json 字符串
     */
    @NotNull
    public static String reqBodyJson(@NotNull PsiParameter parameter) {
        Map<String, Object> fieldMap = new LinkedHashMap<>();
        String name = parameter.getName();
        PsiType type = parameter.getType();
        Object defaultValue = PsiConstantUtils.initializerValue(parameter, type);

        if (type instanceof PsiPrimitiveType) {
            fieldMap.put(name, defaultValue == null ? PsiTypesUtil.getDefaultValue(type) : defaultValue);
        } else if (FieldTypeConstant.FIELD_TYPE.containsKey(type.getPresentableText())) {
            fieldMap.put(name, defaultValue == null ? FieldTypeConstant.FIELD_TYPE.get(type.getPresentableText()) : defaultValue);
        } else {
            PsiClass psiClass = PsiUtil.resolveClassInType(type);
            if (psiClass != null) {
                fieldMap = ParamPsiUtils.getFieldsAndDefaultValue(psiClass, null);
            }
        }

        return GsonFormatUtil.gsonFormat(fieldMap);

    }

    /** @deprecated Use {@link PsiConstantUtils#initializerValue}. */
    @Deprecated
    public static @Nullable Object getDefaultValue(@NotNull PsiVariable parameter, PsiType type) {
        return PsiConstantUtils.initializerValue(parameter, type);
    }

    /**
     * 拼装为 kv 形式的键值对
     *
     * @param requestParam
     * @return
     */
    @NotNull
    public static String reqParamKV(List<RequestParameter> requestParam) {

        if (requestParam == null || requestParam.isEmpty()) {
            return "";
        }

        StringJoiner paramKV = new StringJoiner("&");

        for (RequestParameter param : requestParam) {
            ProgressManager.checkCanceled();
            if (param.getPathVariableName() == null) {
                paramKV.add(param.getName() + "=" + param.getExample());
            }
        }

        return paramKV.toString();
    }

    /**
     * 解析方法中的参数
     *
     * @param psiMethod 方法
     * @return 参数
     */
    public static List<RequestParameter> buildFormParam(PsiMethod psiMethod) {

        if (!psiMethod.hasParameters()) {
            return null;
        }

        PsiParameter[] parameters = psiMethod.getParameterList().getParameters();

        Set<String> paramNameSet = new HashSet<>();
        Set<String> pathNames = new HashSet<>();
        List<RequestParameter> list = new ArrayList<>();
        for (PsiParameter parameter : parameters) {
            ProgressManager.checkCanceled();

            // 有 @RequestBody 注解
            if (AnnotationUtil.isAnnotated(parameter, SpringConstant.REQUEST_BODY, 0)) {
                continue;
            }

            // 有 @RequestHeader 注解
            if (AnnotationUtil.isAnnotated(parameter, SpringConstant.REQUEST_HEADER, 0)) {
                continue;
            }
            if (parameter.hasAnnotation(SpringConstant.COOKIE_VALUE) || parameter.hasAnnotation(SpringConstant.REQUEST_PART)) {
                continue;
            }

            // 需要排除的字段
            if (DocViewUtils.isExcludeParameter(parameter)) {
                continue;
            }
            String parameterName = parameterName(parameter);

            var pathVariable = parameter.getAnnotation(SpringConstant.PATH_VARIABLE);
            if (pathVariable != null) {
                String variable = StringUtils.firstNonBlank(AnnotationUtil.getStringAttributeValue(pathVariable, "name"),
                        AnnotationUtil.getStringAttributeValue(pathVariable, ANNOTATION_VALUE), parameter.getName());
                if (pathNames.add(variable)) {
                    RequestParameter param = buildPramFromParameter(psiMethod, parameter, parameterName);
                    param.setPathVariableName(variable);
                    list.add(param);
                }
                continue;
            }

            // 已经包含该字段
            if (!paramNameSet.add(parameterName)) {
                continue;
            }

            PsiType type = parameter.getType();

            if (type instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(type.getPresentableText())) {
                list.add(buildPramFromParameter(psiMethod, parameter, parameterName));
            } else if (InheritanceUtil.isInheritor(type, "org.springframework.core.io.InputStreamSource")) {
                list.add(buildPramFromParameter(psiMethod, parameter, parameterName));
            } else if (InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_COLLECTION)) {
                list.add(buildPramFromParameter(psiMethod, parameter, parameterName));
            } else if (InheritanceUtil.isInheritor(type, CommonClassNames.JAVA_UTIL_MAP)) {
                list.add(buildPramFromParameter(psiMethod, parameter, parameterName));
            } else {
                if (!GET.equals(SpringEndpoints.httpMethod(psiMethod))) {
                    continue;
                }
                PsiClass fieldClass = PsiUtil.resolveClassInClassTypeOnly(type);
                if (fieldClass == null) {
                    continue;
                }
                // 参数是类, get 请求只有一层
                if (fieldClass.isRecord()) {
                    boolean modelAttribute = parameter.hasAnnotation(SpringConstant.MODEL_ATTRIBUTE);
                    for (PsiRecordComponent component : fieldClass.getRecordComponents()) {
                        ProgressManager.checkCanceled();
                        String componentName = recordQueryParamName(component, modelAttribute);
                        if (!paramNameSet.add(componentName)) {
                            continue;
                        }
                        if (component.getType() instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(component.getType().getPresentableText())) {
                            list.add(buildPramFromComponent(component, componentName));
                        }
                    }
                } else {
                    PsiField[] psiFields = fieldClass.getAllFields();
                    for (PsiField field : psiFields) {
                        ProgressManager.checkCanceled();
                if (DocViewUtils.isExcludeField(field, false)) {
                            continue;
                        }
                        // 已经包含该字段
                        String fieldName = requestParamName(field, DocViewUtils.fieldName(field, false));
                        if (!paramNameSet.add(fieldName)) {
                            continue;
                        }
                        if (field.getType() instanceof PsiPrimitiveType || FieldTypeConstant.FIELD_TYPE.containsKey(field.getType().getPresentableText())) {
                            list.add(buildPramFromField(field, fieldName));
                        }
                    }
                }
            }

        }
        return list;

    }

    @NotNull
    private static RequestParameter buildPramFromField(PsiField field, String parameterName) {

        RequestParameter param = new RequestParameter();
        param.setPsiElement(field);
        param.setRequired(DocViewUtils.isRequired(field));
        param.setName(parameterName);
        param.setDescription(DocViewUtils.fieldDescription(field));
        String example = DocViewUtils.fieldExample(field);
        param.setExample(getExample(field, example));
        PsiType fieldType = field.getType();
        JsonWireType wireType = JacksonPsiUtils.resolveJsonWireType(field, fieldType);
        param.setType(wireType.isOverridden() ? wireType.getJsonType() : fieldType.getPresentableText());
        PsiDocComment comment = DependencySourceComments.documentationField(field).getDocComment();
        param.setSince(CustomPsiCommentUtils.tagDocComment(comment, "since"));
        param.setVersion(CustomPsiCommentUtils.tagDocComment(comment, "version"));

        return param;
    }

    private static RequestParameter buildPramFromComponent(PsiRecordComponent component, String parameterName) {
        RequestParameter param = new RequestParameter();
        param.setPsiElement(component);
        param.setRequired(DocViewUtils.isRequired(component));
        param.setName(parameterName);
        param.setDescription(DocViewUtils.fieldDescription(component));
        param.setExample(getExample(component, ""));
        PsiType componentType = component.getType();
        JsonWireType wireType = JacksonPsiUtils.resolveJsonWireType(component, componentType);
        param.setType(wireType.isOverridden() ? wireType.getJsonType() : componentType.getPresentableText());
        return param;
    }

    private static String recordQueryParamName(PsiRecordComponent component, boolean modelAttribute) {
        PsiAnnotation bindParam = component.getAnnotation(SpringConstant.BIND_PARAM);
        if (bindParam != null) {
            Object value = PsiConstantUtils.constantValue(bindParam.findDeclaredAttributeValue(ANNOTATION_VALUE));
            if (value instanceof String name && !name.isEmpty()) {
                return name;
            }
        }
        if (modelAttribute) {
            return component.getName();
        }
        return requestParamName(component, DocViewUtils.fieldName(component, false));
    }

    private static String requestParamName(PsiModifierListOwner owner, String defaultName) {
        PsiAnnotation requestParam = AnnotationUtil.findAnnotation(owner, SpringConstant.REQUEST_PARAM);
        if (requestParam == null) {
            return defaultName;
        }
        for (JvmAnnotationAttribute attribute : requestParam.getAttributes()) {
            if ("name".equals(attribute.getAttributeName()) || ANNOTATION_VALUE.equals(attribute.getAttributeName())) {
                Object value = ((JvmAnnotationConstantValue) attribute.getAttributeValue()).getConstantValue();
                if (value instanceof String name && StringUtils.isNotBlank(name)) {
                    return name;
                }
            }
        }
        return defaultName;
    }

    private static String getExample(PsiModifierListOwner psiField, String exampleFromComment) {
        PsiAnnotation requestParam = AnnotationUtil.findAnnotation(psiField, SpringConstant.REQUEST_PARAM);
        String springDefault = springDefaultValue(requestParam);
        if (springDefault != null) {
            return springDefault;
        }
        if (psiField instanceof PsiField psiField1) {
            String example = PsiConstantUtils.expressionText(psiField1.getInitializer());
            if (example != null) {
                return example;
            }
        }
        PsiAnnotation minAnnotation = AnnotationUtil.findAnnotation(psiField, ValidationConstant.MIN);
        if (minAnnotation != null) {
            return AnnotationUtil.getLongAttributeValue(minAnnotation, ANNOTATION_VALUE).toString();
        }
        PsiAnnotation maxAnnotation = AnnotationUtil.findAnnotation(psiField, ValidationConstant.MAX);
        if (maxAnnotation != null) {
            return AnnotationUtil.getLongAttributeValue(maxAnnotation, ANNOTATION_VALUE).toString();
        }
        return exampleFromComment;
    }

    @NotNull
    private static RequestParameter buildPramFromParameter(PsiMethod psiMethod, PsiParameter parameter, String parameterName) {

        RequestParameter param = new RequestParameter();
        param.setPsiElement(parameter);
        param.setRequired(isParameterRequired(parameter));
        param.setName(parameterName);
        param.setType(parameter.getType().getPresentableText());
        param.setDescription(parameterDescription(psiMethod, parameter, true));
        String example = parameterMetadata(parameter, ANNOTATION_EXAMPLE);
        PsiAnnotation binding = springBindingAnnotation(parameter);
        if (binding != null && hasCustomSpringDefaultValue(binding)) {
            example = AnnotationUtil.getStringAttributeValue(binding, ANNOTATION_DEFAULT_VALUE);
        } else if (example == null) {
            example = getExample(parameter, null);
        }
        param.setExample(example);
        PsiDocComment docComment = psiMethod.getDocComment();
        param.setSince(CustomPsiCommentUtils.tagDocComment(docComment, "since"));
        param.setVersion(CustomPsiCommentUtils.tagDocComment(docComment, "version"));

        return param;
    }

    private static DocDescription parameterDescription(PsiMethod method, PsiParameter parameter, boolean includeConstraints) {
        PsiDocComment comment = method == null ? null : method.getDocComment();
        var description = DocDescription.local(CustomPsiCommentUtils.paramText(comment, parameter.getName()),
                method == null ? null : CustomPsiCommentUtils.paramDocComment(comment, parameter))
                .with(Source.OPEN_API, parameterMetadata(parameter, "description"));
        return withDescriptionConstraints(description, parameter, includeConstraints);
    }

    static DocDescription withDescriptionConstraints(DocDescription description, PsiModifierListOwner owner,
                                                      boolean includeConstraints) {
        var validation = ValidationDescription.extract(owner);
        String defaultValue = springDefaultValue(AnnotationUtil.findAnnotation(owner, SpringConstant.REQUEST_PARAM));
        var result = validation.appendTo(description, includeConstraints);
        if (defaultValue != null) {
            result = result.with(Source.SPRING_DEFAULT,
                    (validation.constraints().isEmpty() ? " " : "") + "默认值:" + defaultValue + ";", includeConstraints);
        }
        return result;
    }

    public static String getValidatedValue(@NotNull PsiModifierListOwner owner) {
        return withDescriptionConstraints(DocDescription.EMPTY, owner, true).render();
    }

    private static String parameterName(PsiParameter parameter) {
        PsiAnnotation springAnnotation = springBindingAnnotation(parameter);
        if (springAnnotation != null) {
            String springName = AnnotationUtil.getStringAttributeValue(springAnnotation, "name");
            String springValue = AnnotationUtil.getStringAttributeValue(springAnnotation, ANNOTATION_VALUE);
            boolean hasName = StringUtils.isNotBlank(springName);
            boolean hasValue = StringUtils.isNotBlank(springValue);

            if (hasName && hasValue && !springName.equals(springValue)) {
                return parameter.getName();
            }
            if (hasName) {
                return springName;
            }
            if (hasValue) {
                return springValue;
            }
        }

        String openApiName = parameterMetadata(parameter, "name");
        return openApiName == null ? parameter.getName() : openApiName;
    }

    private static String parameterMetadata(PsiParameter parameter, String attributeName) {
        PsiAnnotation openApiParameter = parameter.getAnnotation(SwaggerConstant.PARAMETER);
        if (openApiParameter == null) {
            return null;
        }

        if (ANNOTATION_EXAMPLE.equals(attributeName) && hasCompoundParameterExample(openApiParameter)) {
            return null;
        }

        String value = AnnotationUtil.getStringAttributeValue(openApiParameter, attributeName);
        return StringUtils.isNotBlank(value) ? value : null;
    }

    private static boolean hasCompoundParameterExample(PsiAnnotation openApiParameter) {
        return hasNonEmptyCompoundMember(openApiParameter, "examples")
                || hasNonEmptyCompoundMember(openApiParameter, "content")
                || hasNonEmptyCompoundMember(openApiParameter, "array");
    }

    private static boolean hasNonEmptyCompoundMember(PsiAnnotation annotation, String attributeName) {
        for (PsiNameValuePair attribute : annotation.getParameterList().getAttributes()) {
            ProgressManager.checkCanceled();
            if (attributeName.equals(attribute.getAttributeName())) {
                PsiAnnotationMemberValue value = attribute.getValue();
                if (value instanceof PsiArrayInitializerMemberValue arrayValue) {
                    return arrayValue.getInitializers().length > 0;
                }
                if (value instanceof PsiAnnotation nestedAnnotation) {
                    return nestedAnnotation.getParameterList().getAttributes().length > 0;
                }
                return false;
            }
        }
        return false;
    }

    private static PsiAnnotation springBindingAnnotation(PsiParameter parameter) {
        for (String annotationName : List.of(SpringConstant.REQUEST_PARAM, SpringConstant.PATH_VARIABLE,
                SpringConstant.REQUEST_HEADER, SpringConstant.COOKIE_VALUE, SpringConstant.REQUEST_PART)) {
            ProgressManager.checkCanceled();
            PsiAnnotation annotation = parameter.getAnnotation(annotationName);
            if (annotation != null) {
                return annotation;
            }
        }
        return null;
    }

    private static boolean isParameterRequired(PsiParameter parameter) {
        Settings settings = Settings.getInstance(parameter.getProject());
        if (AnnotationUtil.isAnnotated(parameter, settings.getRequiredFieldAnnotation(), 0)) {
            return true;
        }

        PsiAnnotation springAnnotation = springBindingAnnotation(parameter);
        if (springAnnotation != null) {
            String annotationName = springAnnotation.getQualifiedName();
            if ((SpringConstant.REQUEST_PARAM.equals(annotationName) || SpringConstant.REQUEST_HEADER.equals(annotationName)
                    || SpringConstant.COOKIE_VALUE.equals(annotationName))
                    && hasCustomSpringDefaultValue(springAnnotation)) {
                return false;
            }

            if ((SpringConstant.COOKIE_VALUE.equals(annotationName) || SpringConstant.REQUEST_PART.equals(annotationName))
                    && isOptional(parameter.getType())) {
                return false;
            }
            Boolean required = declaredBooleanValue(springAnnotation, "required");
            return !Boolean.FALSE.equals(required);
        }

        PsiAnnotation openApiParameter = parameter.getAnnotation(SwaggerConstant.PARAMETER);
        Boolean openApiRequired = openApiParameter == null ? null : declaredBooleanValue(openApiParameter, "required");
        return openApiRequired == null ? DocViewUtils.isRequired(parameter) : openApiRequired;
    }

    private static boolean hasCustomSpringDefaultValue(PsiAnnotation annotation) {
        return springDefaultValue(annotation) != null;
    }

    /** null means absent; an explicit empty string is a real Spring default. */
    private static @Nullable String springDefaultValue(@Nullable PsiAnnotation annotation) {
        if (annotation == null || annotation.findDeclaredAttributeValue(ANNOTATION_DEFAULT_VALUE) == null) {
            return null;
        }
        String value = AnnotationUtil.getStringAttributeValue(annotation, ANNOTATION_DEFAULT_VALUE);
        return SPRING_DEFAULT_VALUE_SENTINEL.equals(value) ? null : value;
    }

    private static Boolean declaredBooleanValue(PsiAnnotation annotation, String attributeName) {
        for (PsiNameValuePair attribute : annotation.getParameterList().getAttributes()) {
            ProgressManager.checkCanceled();
            if (attributeName.equals(attribute.getAttributeName())) {
                String value = attribute.getLiteralValue();
                if ("true".equalsIgnoreCase(value)) {
                    return true;
                }
                if ("false".equalsIgnoreCase(value)) {
                    return false;
                }
                return null;
            }
        }
        return null;
    }

}
