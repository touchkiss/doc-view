package com.liuzhihang.doc.view.ui.settings.javadoc;

import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.ui.settings.comment.CommentSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.comment.CommentSettingsEditor;

import java.util.List;

public final class JavadocSettingsConfigurable extends CommentSettingsConfigurable {
    @Override
    public String getDisplayName() {
        return "EasyDocJavadoc";
    }

    @Override
    protected void configure(CommentSettingsEditor editor) {
        editor.author(EasyDocConfig::getAuthor, EasyDocConfig::setAuthor);
        editor.dateFormat(EasyDocConfig::getDateFormat, EasyDocConfig::setDateFormat);
        List<String> coverModes = List.of(EasyDocConfig.COVER_MODE_IGNORE, EasyDocConfig.COVER_MODE_MERGE,
                EasyDocConfig.COVER_MODE_FORCE);
        editor.choices("注释覆盖模式", EasyDocConfig::getCoverMode, EasyDocConfig::setCoverMode, coverModes, coverModes);
        editor.choices("类注释优先级", EasyDocConfig::getDocPriority, EasyDocConfig::setDocPriority,
                List.of(EasyDocConfig.DOC_FIRST, EasyDocConfig.ONLY_TRANSLATE), List.of("类注释优先", "仅翻译"));
        editor.fieldStyle(EasyDocConfig::getSimpleFieldDoc, EasyDocConfig::setSimpleFieldDoc);
        editor.choices("返回值样式", EasyDocConfig::getMethodReturnType, EasyDocConfig::setMethodReturnType,
                List.of(EasyDocConfig.CODE_RETURN_TYPE, EasyDocConfig.LINK_RETURN_TYPE, EasyDocConfig.DOC_RETURN_TYPE),
                List.of("code模式", "link模式", "注释模式"));
    }
}
