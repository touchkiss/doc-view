package com.liuzhihang.doc.view.constant;

import java.util.Set;

import com.google.common.collect.ImmutableSet;

/** 源码注释配置中使用的翻译方式与模型名称。 */
public final class TranslationConstant {
    private TranslationConstant() {}

    public static final String TENCENT_TRANSLATOR = "腾讯翻译";
    public static final String BAIDU_TRANSLATOR = "百度翻译";
    public static final String YOUDAO_TRANSLATOR = "有道翻译";
    public static final String JINSHAN_TRANSLATOR = "金山翻译";
    public static final String ALIYUN_TRANSLATOR = "阿里云翻译";
    public static final String YOUDAO_AI_TRANSLATOR = "有道智云翻译";
    public static final String MICROSOFT_TRANSLATOR = "微软翻译";
    public static final String MICROSOFT_FREE_TRANSLATOR = "微软免费翻译";
    public static final String GOOGLE_TRANSLATOR = "谷歌翻译";
    public static final String GOOGLE_FREE_TRANSLATOR = "谷歌免费翻译";
    public static final String CHATGLM_GPT = "智谱清言";
    public static final String OPENAI_GPT = "通用大模型(OpenAI格式)";
    public static final String LOCAL_DICTIONARY = "本地词典";
    public static final String CUSTOM_URL = "自定义HTTP接口";
    public static final String SIMPLE_SPLITTER = "仅单词分割";
    public static final String CLOSE_TRANSLATOR = "关闭（只使用自定义翻译）";

    /** 可用翻译设置 */
    public static final Set<String> ENABLE_TRANSLATOR_SET = ImmutableSet.of(YOUDAO_TRANSLATOR,
        BAIDU_TRANSLATOR, TENCENT_TRANSLATOR, ALIYUN_TRANSLATOR, YOUDAO_AI_TRANSLATOR,
        MICROSOFT_TRANSLATOR, MICROSOFT_FREE_TRANSLATOR, GOOGLE_TRANSLATOR,
        GOOGLE_FREE_TRANSLATOR, CHATGLM_GPT, OPENAI_GPT, LOCAL_DICTIONARY,
        SIMPLE_SPLITTER, CLOSE_TRANSLATOR, CUSTOM_URL);

    /** AI翻译集合 */
    public static final Set<String> AI_TRANSLATOR = ImmutableSet.of(CHATGLM_GPT, OPENAI_GPT);
}
