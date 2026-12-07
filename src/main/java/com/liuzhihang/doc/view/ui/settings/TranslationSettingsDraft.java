package com.liuzhihang.doc.view.ui.settings;

import java.net.URI;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import com.intellij.openapi.options.ConfigurationException;
import com.liuzhihang.doc.view.constant.TranslationConstant;
import com.liuzhihang.doc.view.utils.HttpUtils;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.exception.ModelRequestException;
import com.liuzhihang.doc.view.service.gpt.impl.OpenAiGptSupplier;
import org.apache.commons.lang3.StringUtils;

final class TranslationSettingsDraft {
    private final String translator;
    private final String timeout;
    private final String httpMethod;
    private final EnumMap<TranslationField, String> values = new EnumMap<>(TranslationField.class);

    TranslationSettingsDraft(String translator, String timeout, String httpMethod,
                             Function<TranslationField, String> source) {
        this.translator = translator;
        this.timeout = timeout;
        this.httpMethod = Objects.requireNonNullElse(httpMethod, "GET");
        for (TranslationField field : TranslationField.values()) {
            values.put(field, StringUtils.defaultString(source.apply(field)));
        }
    }

    static TranslationSettingsDraft from(EasyDocConfig config) {
        return new TranslationSettingsDraft(config.getTranslator(), String.valueOf(config.getTimeout()),
            config.getCustomHttpMethod(), field -> field.read.apply(config));
    }

    String translator() {
        return translator;
    }

    String timeout() {
        return timeout;
    }

    String httpMethod() {
        return httpMethod;
    }

    String value(TranslationField field) {
        return values.get(field);
    }

    boolean isModified(EasyDocConfig config) {
        var saved = from(config);
        return !Objects.equals(translator, saved.translator) || !Objects.equals(timeout, saved.timeout)
            || !Objects.equals(httpMethod, saved.httpMethod) || !values.equals(saved.values);
    }

    void applyTo(EasyDocConfig config) throws ConfigurationException {
        if (translator == null || !TranslationConstant.ENABLE_TRANSLATOR_SET.contains(translator)) {
            throw new ConfigurationException("请选择正确的翻译方式");
        }
        for (TranslationField field : TranslationField.values()) {
            if (field.provider.equals(translator) && field.requiredMessage != null && StringUtils.isBlank(value(field))) {
                throw new ConfigurationException(field.requiredMessage);
            }
        }
        String customUrl = StringUtils.strip(value(TranslationField.CUSTOM_URL));
        if (TranslationConstant.CUSTOM_URL.equals(translator)) {
            validateCustomUrl(customUrl);
        }
        if (TranslationConstant.OPENAI_GPT.equals(translator)) {
            validateModel();
        }
        int parsedTimeout = parseTimeout();
        config.setTranslator(translator);
        config.setTimeout(parsedTimeout);
        config.setCustomHttpMethod(httpMethod);
        values.forEach((field, text) -> field.write.accept(config, field == TranslationField.CUSTOM_URL ? customUrl : text));
    }

    private void validateModel() throws ConfigurationException {
        URI address;
        try {
            address = OpenAiGptSupplier.resolveEndpoint(value(TranslationField.OPEN_AI_API_URL));
        } catch (ModelRequestException e) {
            throw new ConfigurationException(e.getMessage());
        }
        if (StringUtils.isBlank(value(TranslationField.OPEN_AI_API_KEY)) && !HttpUtils.isLoopback(address.getHost())) {
            throw new ConfigurationException("API 密钥不能为空");
        }
        if (StringUtils.isBlank(value(TranslationField.OPEN_AI_MODEL))) {
            throw new ConfigurationException("API模型不能为空");
        }
    }

    private static void validateCustomUrl(String url) throws ConfigurationException {
        if (!url.startsWith("http")) {
            throw new ConfigurationException("自定义地址只支持http或https接口");
        }
        for (String placeholder : List.of("{from}", "{to}", "{query}")) {
            if (!url.contains(placeholder)) {
                throw new ConfigurationException("自定义地址需要包含" + placeholder + "占位符，请查看说明文档");
            }
        }
    }

    private int parseTimeout() throws ConfigurationException {
        if (timeout == null || !timeout.matches("^[1-9][0-9]*$")) {
            throw new ConfigurationException("超时时间必须为数字");
        }
        try {
            return Integer.parseInt(timeout);
        } catch (NumberFormatException e) {
            throw new ConfigurationException("超时时间超过可用范围");
        }
    }
}
