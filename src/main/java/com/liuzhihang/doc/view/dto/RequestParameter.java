package com.liuzhihang.doc.view.dto;

import com.intellij.psi.PsiElement;
import lombok.Data;

/**
 * 接口文档中的请求参数，记录名称、类型和示例。
 *
 * @author liuzhihang
 * @date 2020/2/27 16:39
 */
@Data
public class RequestParameter {


    /**
     * 参数的 psiElement
     */
    private PsiElement psiElement;

    /**
     * 是否必须
     */
    private Boolean required;
    /**
     * 参数名
     */
    private String name;

    /** Spring 路径模板中的绑定名称，可与 OpenAPI 展示名称不同。 */
    private String pathVariableName;
    /**
     * 参数示例
     */
    private String example;

    /**
     * 参数描述
     */
    private DocDescription description = DocDescription.legacy(null);

    public String getDesc() {
        return description.render();
    }

    public void setDesc(String desc) {
        description = DocDescription.legacy(desc);
    }

    /**
     * 类型
     */
    private String type;


    /**
     * since
     */
    private String since;

    /**
     * version
     */
    private String version;
}
