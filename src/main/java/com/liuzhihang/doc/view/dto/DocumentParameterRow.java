package com.liuzhihang.doc.view.dto;

import com.intellij.psi.PsiElement;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 供文档模板和参数编辑器使用的参数行，包含展示层级。
 *
 * @author liuzhihang
 * @date 2020/2/27 16:39
 */
@Data
public class DocumentParameterRow {

    /**
     * 参数的 psiElement
     */
    private PsiElement psiElement;

    /**
     * 前缀 1
     */
    private String prefixSymbol1 = "";

    /**
     * 前缀 2
     */
    private String prefixSymbol2 = "";
    /**
     * 控制 tab 的数量
     */
    private int tabCount = 0;

    /**
     * 参数名
     */
    private String name;

    /**
     * 类型
     */
    private String type;

    /**
     * 是否必须
     */
    private Boolean required;

    /**
     * 参数示例
     */
    private String example;

    /**
     * 参数描述
     */
    private DocDescription description = DocDescription.EMPTY;

    public String getDesc() {
        return description.render();
    }

    public void setDesc(String desc) {
        description = DocDescription.legacy(desc);
    }

    /**
     * since
     */
    private String since;

    /**
     * version
     */
    private String version;

    /**
     * 子
     */
    private List<DocumentParameterRow> childList = new ArrayList<>();

    /**
     * 是否是集合
     */
    private boolean isCollection = false;

    /**
     * 是否是 map
     */
    private boolean isMap = false;

    /** True only for parser-created element/key/value container nodes. */
    private boolean syntheticContainerNode;

    private boolean omitFromExample;
}
