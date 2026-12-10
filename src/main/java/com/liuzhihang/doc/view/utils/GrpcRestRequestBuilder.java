package com.liuzhihang.doc.view.utils;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class GrpcRestRequestBuilder {
    private GrpcRestRequestBuilder() {}
    public static String build(String host, String service, String method, List<String[]> fields, boolean json5,
                               @Nullable String methodComment) {
        return build(host, service, method, ProtoGrpcUtils.generateJsonBody(fields, json5), json5 ? methodComment : null);
    }

    public static String build(String host, String service, String method, String body, @Nullable String methodComment) {
        String address = host.replaceFirst("/+$", "");
        if (address.startsWith("http://")) {
            address = address.substring(7);
        } else if (address.startsWith("https://")) {
            address = "grpcs://" + address.substring(8);
        }
        StringBuilder text = new StringBuilder("### ").append(service).append('/').append(method).append('\n');
        if (methodComment != null && !methodComment.isBlank()) {
            for (String line : methodComment.split("\\R")) {
                text.append("# ").append(line).append('\n');
            }
        }
        return text.append("GRPC ").append(address).append('/').append(service).append('/').append(method)
                .append("\n\n").append(body).append('\n').toString();
    }
}
