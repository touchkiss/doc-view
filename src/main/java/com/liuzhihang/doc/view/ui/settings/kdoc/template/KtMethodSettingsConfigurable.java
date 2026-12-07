package com.liuzhihang.doc.view.ui.settings.kdoc.template;

import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.ui.settings.template.TemplateSettingsConfigurable;
import com.liuzhihang.doc.view.ui.settings.template.TemplateTarget;

public final class KtMethodSettingsConfigurable extends TemplateSettingsConfigurable {
    public KtMethodSettingsConfigurable() {
        super("EasyDocKtMethodTemplate", "kdoc", TemplateTarget.METHOD, EasyDocConfig::getKdocMethodTemplateConfig);
    }
}
