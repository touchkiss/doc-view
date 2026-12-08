package com.liuzhihang.doc.view.dto;

import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiMethod;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import com.liuzhihang.doc.view.enums.FrameworkEnum;
import lombok.Data;

import java.util.List;

/**
 * 从源码解析出的 Spring 接口、Dubbo 方法或 POJO 文档。
 *
 * @author liuzhihang
 * @date 2020/2/28 10:32
 */
@Data
public class CodeDocument {

    /**
     * 当前接口所在的类
     */
    private PsiClass psiClass;

    /**
     * 当前接口的方法
     */
    private PsiMethod psiMethod;

    /**
     * 文档标题, 方法所属的类
     */
    private String docTitle;

    /**
     * 接口方法所属类的标签
     * <p>
     * swagger @Api(tags = {"用户接口相关", "用户11"})
     * swagger3 @Tags
     */
    private String[] classTags;

    /**
     * 接口方法的标签
     * <p>
     * swagger @ApiOperation(value = "查询用户", tags = "用户接口 xxx")
     * swagger3 @Operation(summary = "用户接口 1", tags = "测试")
     */
    private String[] tags;

    /**
     * 文档名称
     */
    private String name;

    /**
     * 文档描述
     */
    private DocDescription description = DocDescription.legacy(null);

    public String getDesc() {
        return description.render();
    }

    public void setDesc(String desc) {
        description = DocDescription.legacy(desc);
    }

    /** 方法 Javadoc 声明的生效时间。 */
    private String since;

    /** 方法 Javadoc 声明的接口版本。 */
    private String version;

    /**
     * 环境地址
     */
    private List<String> domain;

    /**
     * 接口地址
     */
    private String path;

    /**
     * 请求方式 GET POST PUT DELETE HEAD OPTIONS PATCH
     */
    private String method;

    /**
     * 变动说明
     */
    private String changeLog;

    /**
     * headers
     */
    private List<RequestHeader> headerList;

    /**
     * 请求参数
     */
    private SchemaNode reqBody = new SchemaNode();

    /**
     * 返回参数
     */
    private SchemaNode respBody = new SchemaNode();

    /**
     * 请求参数
     */
    private List<RequestParameter> reqParamList;

    private List<MultipartPart> multipartParts = List.of();

    /**
     * body 参数
     */
    private String reqBodyExample;

    /**
     * form 参数
     */
    private String reqFormExample;

    /**
     * 请求参数类型 json/form
     */
    private ContentTypeEnum contentType;

    /**
     * 返回参数
     */
    private String respExample;

    /**
     * 备注
     */
    private String remark;

    private FrameworkEnum type;

    public CodeDocument(String name) {
        this.name = name;
    }

    public CodeDocument() {
    }

}
