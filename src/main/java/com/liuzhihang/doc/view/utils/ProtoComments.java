package com.liuzhihang.doc.view.utils;

import com.intellij.protobuf.lang.psi.PbCommentOwner;
import com.intellij.psi.PsiComment;

import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class ProtoComments {
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");

    private ProtoComments() {}

    static String description(PbCommentOwner owner) {
        var comments = owner.getLeadingComments();
        if (comments.isEmpty()) {
            comments = owner.getTrailingComments();
        }
        return comments.stream()
                .map(PsiComment::getText)
                .map(ProtoComments::stripDelimiters)
                .flatMap(LINE_BREAK::splitAsStream)
                .map(line -> line.strip().replaceFirst("^\\*", "").strip())
                .filter(line -> !line.isEmpty())
                .collect(Collectors.joining("\n"));
    }

    private static String stripDelimiters(String comment) {
        if (comment.startsWith("//")) {
            return comment.substring(2);
        }
        if (comment.startsWith("/*") && comment.endsWith("*/") && comment.length() >= 4) {
            return comment.substring(2, comment.length() - 2);
        }
        return comment;
    }
}
