package com.liuzhihang.doc.view.ui.settings;

import javax.swing.*;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.options.ConfigurationException;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;
import com.liuzhihang.doc.view.service.translator.TranslatorService;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.Nullable;

/**
 * 通用设置 可配置
 *
 * @author wangchao
 * @date 2019/08/25
 */
public class CommonSettingsConfigurable implements Configurable {

    /** 配置 */
    private final EasyDocConfig config = EasyDocConfigComponent.currentSettings();
    /** 视图（懒加载：Settings 树 isBeta/asPromo 会实例化 Configurable，不应在此时构建 UI） */
    private CommonSettingsView view;

    private CommonSettingsView getView() {
        if (view == null) {
            view = new CommonSettingsView();
        }
        return view;
    }

    @Nls
    @Override
    public String getDisplayName() {
        return "源码注释与 AI";
    }

    @Nullable
    @Override
    public JComponent createComponent() {
        return getView().getComponent();
    }

    @Override
    public boolean isModified() {
        return view != null && (view.translationDraft().isModified(config) || view.isMappingsModified());
    }

    @Override
    public void apply() throws ConfigurationException {
        CommonSettingsView view = getView();
        view.translationDraft().applyTo(config);
        view.resetTranslation();
        view.applyMappings();
        ApplicationManager.getApplication().getService(TranslatorService.class).clearCache();
    }

    @Override
    public void reset() {
        getView().refresh();
    }

    @Override
    public void disposeUIResources() {
        view = null;
    }
}
