package com.liuzhihang.doc.view.dto;

/** One field in a multipart request body. */
public record MultipartPart(SchemaNode schema, String contentType, boolean file) {
}
