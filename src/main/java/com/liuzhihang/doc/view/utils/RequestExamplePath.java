package com.liuzhihang.doc.view.utils;

import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.dto.RequestParameter;
import org.apache.commons.lang3.StringUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resolves URI template segments while keeping query and form inputs separate. */
public record RequestExamplePath(String path, List<RequestParameter> remaining, boolean hasPathVariables) {
    private static final Pattern VARIABLE = Pattern.compile("\\{([^{}:/]+)(?::(?:[^{}]|\\{[^{}]*})+)?}");
    private static final Set<String> INTEGER_TYPES = Set.of("byte", "Byte", "short", "Short", "int", "Integer", "long", "Long");

    public static RequestExamplePath resolve(CodeDocument doc) {
        String path = StringUtils.defaultString(doc.getPath());
        var remaining = new ArrayList<RequestParameter>();
        var variables = new LinkedHashMap<String, RequestParameter>();
        if (doc.getReqParamList() != null) {
            for (RequestParameter param : doc.getReqParamList()) {
                if (param == null || StringUtils.isBlank(param.getName())) {
                    continue;
                }
                String variable = param.getPathVariableName();
                // Manually constructed documents can lack Spring binding metadata.
                if (variable == null && param.getPsiElement() == null && path.contains("{" + param.getName() + "}")) {
                    variable = param.getName();
                }
                if (variable == null) {
                    remaining.add(param);
                } else {
                    variables.put(variable, param);
                }
            }
        }
        String resolved = VARIABLE.matcher(path).replaceAll(match -> {
            RequestParameter param = variables.get(match.group(1));
            String value = param == null ? null : param.getExample();
            if (param != null && StringUtils.isBlank(value) && param.getType() != null && INTEGER_TYPES.contains(param.getType())
                    && !match.group().contains(":")) {
                value = "1";
            }
            return Matcher.quoteReplacement(StringUtils.isBlank(value) ? match.group() : encode(value));
        });
        return new RequestExamplePath(resolved, remaining, !variables.isEmpty());
    }

    public static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
