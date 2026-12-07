package com.liuzhihang.doc.view.ui.settings;

import java.util.function.BiConsumer;
import java.util.function.Function;

import com.liuzhihang.doc.view.constant.TranslationConstant;
import com.liuzhihang.doc.view.config.EasyDocConfig;

enum TranslationField {
    APP_ID(TranslationConstant.BAIDU_TRANSLATOR, EasyDocConfig::getAppId, EasyDocConfig::setAppId,
        "appId不能为空"),
    TOKEN(TranslationConstant.BAIDU_TRANSLATOR, EasyDocConfig::getToken, EasyDocConfig::setToken,
        "密钥不能为空"),
    SECRET_KEY(TranslationConstant.TENCENT_TRANSLATOR, EasyDocConfig::getSecretKey, EasyDocConfig::setSecretKey,
        "secretKey不能为空"),
    SECRET_ID(TranslationConstant.TENCENT_TRANSLATOR, EasyDocConfig::getSecretId, EasyDocConfig::setSecretId,
        "secretId不能为空"),
    ACCESS_KEY_ID(TranslationConstant.ALIYUN_TRANSLATOR, EasyDocConfig::getAccessKeyId, EasyDocConfig::setAccessKeyId,
        "accessKeyId不能为空"),
    ACCESS_KEY_SECRET(TranslationConstant.ALIYUN_TRANSLATOR, EasyDocConfig::getAccessKeySecret, EasyDocConfig::setAccessKeySecret,
        "accessKeySecret不能为空"),
    YOUDAO_APP_KEY(TranslationConstant.YOUDAO_AI_TRANSLATOR, EasyDocConfig::getYoudaoAppKey, EasyDocConfig::setYoudaoAppKey,
        "appKey不能为空"),
    YOUDAO_APP_SECRET(TranslationConstant.YOUDAO_AI_TRANSLATOR, EasyDocConfig::getYoudaoAppSecret, EasyDocConfig::setYoudaoAppSecret,
        "appSecret不能为空"),
    MICROSOFT_KEY(TranslationConstant.MICROSOFT_TRANSLATOR, EasyDocConfig::getMicrosoftKey, EasyDocConfig::setMicrosoftKey,
        "microsoftKey不能为空"),
    MICROSOFT_REGION(TranslationConstant.MICROSOFT_TRANSLATOR, EasyDocConfig::getMicrosoftRegion, EasyDocConfig::setMicrosoftRegion,
        null),
    GOOGLE_KEY(TranslationConstant.GOOGLE_TRANSLATOR, EasyDocConfig::getGoogleKey, EasyDocConfig::setGoogleKey,
        "googleKey不能为空"),
    CHAT_GLM_API_KEY(TranslationConstant.CHATGLM_GPT, EasyDocConfig::getChatGlmApiKey, EasyDocConfig::setChatGlmApiKey,
        "apiKey不能为空"),
    OPEN_AI_API_URL(TranslationConstant.OPENAI_GPT, EasyDocConfig::getOpenAiApiUrl, EasyDocConfig::setOpenAiApiUrl,
        null),
    OPEN_AI_API_KEY(TranslationConstant.OPENAI_GPT, EasyDocConfig::getOpenAiApiKey, EasyDocConfig::setOpenAiApiKey,
        null),
    OPEN_AI_MODEL(TranslationConstant.OPENAI_GPT, EasyDocConfig::getOpenAiModel, EasyDocConfig::setOpenAiModel,
        null),
    CUSTOM_URL(TranslationConstant.CUSTOM_URL, EasyDocConfig::getCustomUrl, EasyDocConfig::setCustomUrl,
        "自定义地址不能为空");

    final String provider;
    final Function<EasyDocConfig, String> read;
    final BiConsumer<EasyDocConfig, String> write;
    final String requiredMessage;

    TranslationField(String provider, Function<EasyDocConfig, String> read, BiConsumer<EasyDocConfig, String> write,
                     String requiredMessage) {
        this.provider = provider;
        this.read = read;
        this.write = write;
        this.requiredMessage = requiredMessage;
    }
}
