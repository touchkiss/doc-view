package com.liuzhihang.doc.view.config;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.project.Project;
import com.intellij.util.xmlb.XmlSerializerUtil;
import com.liuzhihang.doc.view.constant.LombokConstant;
import com.liuzhihang.doc.view.constant.SpringConstant;
import com.liuzhihang.doc.view.constant.ValidationConstant;
import lombok.Data;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 配置持久保存
 * <p>
 * <p>
 * See <a href="http://www.jetbrains.org/intellij/sdk/docs/basics/persisting_state_of_components.html">IntelliJ Platform SDK DevGuide</a>
 *
 * @author liuzhihang
 * @date 2020/2/27 19:02
 */
@Data
@State(name = "DocViewSettingsComponent", storages = {@Storage("DocViewSettings.xml")})
public class Settings implements PersistentStateComponent<Settings> {

    private Boolean titleClassComment = true;
    private Boolean titleUseSimpleClassName = true;
    private Boolean titleUseFullClassName = true;

    /**
     * 接口名字
     */
    private Boolean nameUseSwagger3 = true;
    private Boolean nameUseSwagger = true;
    private Boolean nameMethodComment = true;

    /**
     * 文档描述
     */
    private Boolean descUseSwagger3 = true;
    private Boolean descUseSwagger = true;

    /**
     * 字段名称取 JsonProperty 注解
     */
    private Boolean fieldNameJsonProperty = true;
    /**
     * 字段名称形式，默认snake_case
     */
    private Boolean  fieldNameCaseType = true;

    /**
     * 是否合并导出
     */
    private Boolean mergeExport = true;

    /**
     * 是否显示边栏标记
     */
    private Boolean lineMarker = true;
    private boolean generatedRequestJson5 = true;
    private Boolean includeNormalInterface = false;

    /**
     * 包含类注解名称
     */
    private Set<String> containClassAnnotationName = new HashSet<>(List.of(SpringConstant.CONTROLLER, SpringConstant.REST_CONTROLLER, SpringConstant.FEIGN_CLIENT));

    /**
     * 包含方法注解名称
     */
    private Set<String> containMethodAnnotationName = new HashSet<>(List.of(
            SpringConstant.GET_MAPPING,
            SpringConstant.POST_MAPPING,
            SpringConstant.PUT_MAPPING,
            SpringConstant.DELETE_MAPPING,
            SpringConstant.PATCH_MAPPING,
            SpringConstant.REQUEST_MAPPING));

    /**
     * 包含lombok.data，认为是pojo类
     */
    private Set<String> containPojoClassAnnotationName = new HashSet<>(List.of(SpringConstant.DATA));


    /**
     * 字段必填注解
     */
    private Set<String> requiredFieldAnnotation = defaultRequiredFieldAnnotations();

    /**
     * 字段名称注解
     */
    private Set<String> fieldNameAnnotation = new HashSet<>(List.of("com.fasterxml.jackson.annotation.JsonProperty"));


    /**
     * 排除字段
     */
    private Set<String> excludeFieldNames = new HashSet<>(List.of("serialVersionUID"));

    /**
     * 排除字段
     */
    private Set<String> excludeParameterType = new HashSet<>(List.of(
            "javax.servlet.ServletResponse",
            "javax.servlet.ServletRequest",
            "javax.servlet.http.HttpServletResponse",
            "javax.servlet.http.HttpServletRequest",
            "jakarta.servlet.ServletResponse",
            "jakarta.servlet.ServletRequest",
            "jakarta.servlet.http.HttpServletResponse",
            "jakarta.servlet.http.HttpServletRequest"));

    /**
     * 被注解的字段需要过滤掉
     */
    private Set<String> excludeFieldAnnotation = new HashSet<>(List.of(
            "javax.annotation.Resource",
            "jakarta.annotation.Resource",
            "org.springframework.beans.factory.annotation.Autowired",
            "org.apache.dubbo.config.annotation.Reference",
            "org.apache.dubbo.config.annotation.DubboReference"));

    /**
     * 被注解的字段需要过滤掉
     */
    private Set<String> excludeClassPackage = new HashSet<>(List.of("com.baomidou.mybatisplus.extension.activerecord.Model"));

    /**
     * 子属性缩进符
     */
    private String prefixSymbol1 = "";
    private String prefixSymbol2 = "-->";

    /**
     * 实体独立
     */
    private Boolean separateParam = false;

    /**
     * URL 重写规则, 按顺序依次应用到 REST 接口路径上.
     */
    private List<UrlRewriteRule> urlRewriteRules = new ArrayList<>();

    /**
     * Copy cURL 动作复制到剪贴板时使用的域名, 默认 http://localhost:8080
     */
    public static final String DEFAULT_CURL_COPY_HOST = "http://localhost:8080";

    /**
     * 生成文档（预览 / 导出 / 上传）中 curl 示例使用的域名, 默认保持 {{host}} 占位符不变
     */
    public static final String DEFAULT_CURL_DOC_HOST = "{{host}}";

    /**
     * Copy gRPC cURL 动作使用的域名, 默认 http://localhost:9090
     */
    public static final String DEFAULT_GRPC_CURL_HOST = "http://localhost:9090";

    /**
     * Copy cURL 域名, 原样使用, 允许填 {{order-web}} 这类非 URL 的网关标识
     */
    private String curlCopyHost = DEFAULT_CURL_COPY_HOST;

    /**
     * 生成文档中 curl 示例的域名, 默认 {{host}} 即不做替换, 使上传到 YApi 等平台的文档与环境无关
     */
    private String curlDocHost = DEFAULT_CURL_DOC_HOST;

    /**
     * Copy gRPC cURL 域名, 原样使用, 不自动增删 scheme
     */
    private String grpcCurlHost = DEFAULT_GRPC_CURL_HOST;


    private static Set<String> defaultRequiredFieldAnnotations() {
        Set<String> annotations = new HashSet<>();
        annotations.addAll(Arrays.asList(ValidationConstant.NOT_BLANK));
        annotations.addAll(Arrays.asList(ValidationConstant.NOT_EMPTY));
        annotations.addAll(Arrays.asList(ValidationConstant.NOT_NULL));
        annotations.add(LombokConstant.NON_NULL);
        return annotations;
    }

    public static Settings getInstance(@NotNull Project project) {
        return project.getService(Settings.class);
    }


    @Nullable
    @Override
    public Settings getState() {
        return this;
    }

    @Override
    public void loadState(@NotNull Settings state) {
        XmlSerializerUtil.copyBean(state, this);
        // Old builds accidentally stored each pair as Arrays.toString(...), not annotation FQNs.
        // Migrate only those exact known values; respect empty and user-defined source lists.
        if (requiredFieldAnnotation != null) {
            requiredFieldAnnotation = new HashSet<>(requiredFieldAnnotation);
            for (String[] names : List.of(ValidationConstant.NOT_BLANK, ValidationConstant.NOT_EMPTY, ValidationConstant.NOT_NULL)) {
                if (requiredFieldAnnotation.remove(Arrays.toString(names))) {
                    requiredFieldAnnotation.addAll(Arrays.asList(names));
                }
            }
        }
    }


}
