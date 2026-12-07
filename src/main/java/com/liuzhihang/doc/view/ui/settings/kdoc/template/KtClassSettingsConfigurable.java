package com.liuzhihang.doc.view.ui.settings.kdoc.template;

import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.ui.settings.template.TemplateSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.template.TemplateTarget;

public final class KtClassSettingsConfigurable extends TemplateSettingsConfigurable {
    public KtClassSettingsConfigurable() {
        super("EasyDocKtClassTemplate", "kdoc", TemplateTarget.CLASS, EasyDocConfig::getKdocClassTemplateConfig);
    }
}
