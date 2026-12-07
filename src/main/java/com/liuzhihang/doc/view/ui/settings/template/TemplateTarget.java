package com.liuzhihang.doc.view.ui.settings.template;

import java.util.List;
import java.util.Map.Entry;

import static java.util.Map.entry;

public enum TemplateTarget {
    CLASS(List.of(
            entry("$DOC$", "注释信息"),
            entry("$AUTHOR$", "作者信息，可在通用配置里修改作者信息"),
            entry("$DATE$", "日期信息，格式可在通用配置中修改"),
            entry("$SINCE$", "支持的起始版本，默认1.0.0"),
            entry("$SEE$", "父类或者接口链接"),
            entry("$VERSION$", "默认：1.0.0"))),
    METHOD(List.of(
            entry("$DOC$", "注释信息"),
            entry("$PARAMS$", "遍历传入参数并添加注释"),
            entry("$RETURN$", "返回值类型"),
            entry("$THROWS$", "异常类型并注释"),
            entry("$SEE$", "引用传入参数类型和返回值类型"))),
    FIELD(List.of(
            entry("$DOC$", "注释信息"),
            entry("$SEE$", "字段类型")));

    private final List<Entry<String, String>> variables;

    TemplateTarget(List<Entry<String, String>> variables) {
        this.variables = variables;
    }

    List<Entry<String, String>> variables() {
        return variables;
    }
}
