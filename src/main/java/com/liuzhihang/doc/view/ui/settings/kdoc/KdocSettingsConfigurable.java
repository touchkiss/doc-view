package com.liuzhihang.doc.view.ui.settings.kdoc;

import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.ui.settings.comment.CommentSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.comment.CommentSettingsEditor;

import java.util.List;

public final class KdocSettingsConfigurable extends CommentSettingsConfigurable {
    @Override
    public String getDisplayName() {
        return "EasyDocKdoc";
    }

    @Override
    protected void configure(CommentSettingsEditor editor) {
        editor.author(EasyDocConfig::getKdocAuthor, EasyDocConfig::setKdocAuthor);
        editor.dateFormat(EasyDocConfig::getKdocDateFormat, EasyDocConfig::setKdocDateFormat);
        editor.fieldStyle(EasyDocConfig::getKdocSimpleFieldDoc, EasyDocConfig::setKdocSimpleFieldDoc);
        List<String> modes = List.of(EasyDocConfig.NORMAL_PARAM_TYPE, EasyDocConfig.LINK_PARAM_TYPE);
        editor.choices("参数模式", EasyDocConfig::getKdocParamType, EasyDocConfig::setKdocParamType, modes, modes);
    }
}
