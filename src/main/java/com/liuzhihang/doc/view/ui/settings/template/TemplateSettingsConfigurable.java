package com.liuzhihang.doc.view.ui.settings.template;

import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.options.ConfigurationException;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.config.EasyDocConfig.TemplateConfig;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JComponent;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;

public abstract class TemplateSettingsConfigurable implements Configurable {
    private final String displayName;
    private final String language;
    private final TemplateTarget target;
    private final Function<EasyDocConfig, TemplateConfig> selectConfig;
    private TemplateSettingsView view;

    protected TemplateSettingsConfigurable(String displayName, String language, TemplateTarget target,
                                           Function<EasyDocConfig, TemplateConfig> selectConfig) {
        this.displayName = displayName;
        this.language = language;
        this.target = target;
        this.selectConfig = selectConfig;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    private TemplateConfig settings() {
        EasyDocConfig config = EasyDocConfigComponent.currentSettings();
        return selectConfig.apply(config);
    }

    private TemplateSettingsView getView() {
        if (view == null) {
            view = new TemplateSettingsView(target, this::settings);
            view.reset(settings());
        }
        return view;
    }

    @Override
    public JComponent createComponent() {
        return getView().getComponent();
    }

    @Override
    public boolean isModified() {
        if (view == null) {
            return false;
        }
        TemplateConfig config = settings();
        return !Objects.equals(config.getIsDefault(), view.isDefault())
                || !Objects.equals(config.getTemplate(), view.getTemplate());
    }

    @Override
    public void apply() throws ConfigurationException {
        TemplateSettingsView editor = getView();
        String template = editor.getTemplate();
        if (!editor.isDefault()) {
            if (StringUtils.isBlank(template)) {
                throw new ConfigurationException("使用自定义模板，模板不能为空");
            }
            String comment = StringUtils.strip(template);
            if (!comment.startsWith("/**") || !comment.endsWith("*/")) {
                throw new ConfigurationException("模板格式不正确，正确的" + language + "应该以\"/**\"开头，以\"*/\"结束");
            }
        }
        TemplateConfig config = settings();
        config.setIsDefault(editor.isDefault());
        config.setTemplate(template);
        if (config.getCustomMap() == null) {
            config.setCustomMap(new TreeMap<>());
        }
    }

    @Override
    public void reset() {
        if (view != null) {
            view.reset(settings());
        }
    }

    @Override
    public void disposeUIResources() {
        view = null;
    }
}
