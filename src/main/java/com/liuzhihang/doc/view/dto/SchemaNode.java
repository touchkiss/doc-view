package com.liuzhihang.doc.view.dto;


import com.intellij.psi.PsiElement;
import lombok.Getter;
import lombok.Setter;

import java.util.LinkedList;
import java.util.List;

/**
 * 请求或响应结构树中的节点，可表示根、字段或容器元素。
 *
 * @author liuzhihang
 * @date 2020/2/27 16:39
 */
@Getter
@Setter
public class SchemaNode {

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

    /**
     * 初始化时创建集合
     */
    private List<SchemaNode> childList = new LinkedList<>();

    private SchemaNode parent;

    /**
     * 当类型是类时, 全路径
     * 如果是 HashMap 则是内部泛型的类型
     */
    private String qualifiedNameForClassType;

    /**
     * 是否是集合
     */
    private boolean isCollection = false;

    /**
     * 是否是 map
     */
    private boolean isMap = false;

    /** Only parser-created element/key/value wrappers, never a real business field. */
    private boolean syntheticContainerNode;

    /** A null example excluded by Jackson inclusion policy. */
    private boolean omitFromExample;

}
