package com.liuzhihang.doc.view.service.generator;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;

import com.intellij.openapi.diagnostic.Logger;
import com.liuzhihang.doc.view.config.EasyDocConfig;
import com.liuzhihang.doc.view.config.EasyDocConfigComponent;

/** Template variables whose values do not require language-specific PSI. */
public final class CommonCommentVariables {
    private static final Logger LOG = Logger.getInstance(CommonCommentVariables.class);

    public static final VariableGenerator JAVA_AUTHOR = element -> EasyDocConfigComponent.currentSettings().getAuthor();
    public static final VariableGenerator KDOC_AUTHOR = element -> EasyDocConfigComponent.currentSettings().getKdocAuthor();
    public static final VariableGenerator JAVA_DATE = date(EasyDocConfig::getDateFormat);
    public static final VariableGenerator KDOC_DATE = date(EasyDocConfig::getKdocDateFormat);
    public static final VariableGenerator DEFAULT_VERSION = element -> "1.0.0";

    private CommonCommentVariables() {}

    private static VariableGenerator date(Function<EasyDocConfig, String> pattern) {
        return element -> {
            try {
                return LocalDateTime.now().format(DateTimeFormatter.ofPattern(pattern.apply(EasyDocConfigComponent.currentSettings())));
            } catch (RuntimeException e) {
                LOG.error("date format error", e);
                return LocalDateTime.now().format(DateTimeFormatter.ofPattern(EasyDocConfig.DEFAULT_DATE_FORMAT));
            }
        };
    }
}
