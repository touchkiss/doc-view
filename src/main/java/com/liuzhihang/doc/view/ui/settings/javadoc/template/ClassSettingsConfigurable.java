package com.liuzhihang.doc.view.ui.settings.javadoc.template;

import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.ui.settings.template.TemplateSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.template.TemplateTarget;

public final class ClassSettingsConfigurable extends TemplateSettingsConfigurable {
    public ClassSettingsConfigurable() {
        super("EasyDocClassTemplate", "javadoc", TemplateTarget.CLASS, EasyDocConfig::getClassTemplateConfig);
    }
}
