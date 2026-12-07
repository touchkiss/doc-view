package com.liuzhihang.doc.view.dto;

import com.intellij.psi.PsiElement;
import lombok.Data;

/**
 * 接口文档中的 HTTP 请求头。
 *
 * @author liuzhihang
 * @date 2020/2/28 10:40
 */
@Data
public class RequestHeader {

    /**
     * 节点
     */
    private PsiElement psiElement;

    /**
     * 是否必须 1必须 0非必须
     */
    private Boolean required;
    /**
     * 参数名
     */
    private String name;

    /**
     * 值
     */
    private String value;

    /**
     * 参数备注
     */
    private DocDescription description = DocDescription.legacy(null);

    public String getDesc() {
        return description.render();
    }

    public void setDesc(String desc) {
        description = DocDescription.legacy(desc);
    }


}
