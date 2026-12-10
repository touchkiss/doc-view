package com.liuzhihang.doc.view.utils;

import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.psi.*;
import com.liuzhihang.doc.view.render.Json5ExampleRenderer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Utility class for parsing proto file gRPC service definitions.
 * Extracts service names, method names, and request message fields
 * for generating gRPC curl commands.
 *
 * @author liuzhihang
 */
public final class ProtoGrpcUtils {

    private ProtoGrpcUtils() {
    }

    /**
     * Pattern to match rpc method definition: rpc MethodName(RequestType) returns (ResponseType)
     */
    private static final Pattern RPC_METHOD_PATTERN = Pattern.compile(
            "\\s*rpc\\s+(\\w+)\\s*\\((\\w+)\\)\\s*returns\\s*\\((\\w+)\\)");

    private static final Pattern LEADING_RPC_COMMENT = Pattern.compile(
            "(?m)^\\h*(//[^\\r\\n]*(?:\\R\\h*//[^\\r\\n]*)*+|/\\*(?:(?!\\*/)[\\s\\S])*+\\*/)\\h*\\R\\z");
    private static final Pattern TRAILING_RPC_COMMENT = Pattern.compile("\\h*;\\h*//(.*)");

    /**
     * Pattern to match service definition: service ServiceName {
     */
    private static final Pattern SERVICE_PATTERN = Pattern.compile(
            "\\s*service\\s+(\\w+)\\s*\\{");


    /**
     * Pattern to match field definition: type fieldName = number;
     */
    private static final Pattern FIELD_PATTERN = Pattern.compile(
            "\\s*(\\w+(?:<[^>]+>)?)\\s+(\\w+)\\s*=\\s*\\d+");

    /**
     * Check if the cursor is on a proto gRPC method definition.
     *
     * @param editor the editor
     * @param psiFile the psi file
     * @return true if cursor is on an rpc method definition
     */
    public static boolean isGrpcMethod(@NotNull Editor editor, @NotNull PsiFile psiFile) {
        if (!isProtoFile(psiFile)) {
            return false;
        }

        return RPC_METHOD_PATTERN.matcher(getCurrentLine(editor)).find();
    }

    /**
     * Check if the file is a proto file.
     *
     * @param psiFile the psi file
     * @return true if file is a proto file
     */
    public static boolean isProtoFile(@NotNull PsiFile psiFile) {
        FileType fileType = psiFile.getFileType();
        return fileType.getName().equalsIgnoreCase("PROTO") ||
                psiFile.getName().endsWith(".proto");
    }

    /**
     * Extract the current line from editor.
     *
     * @param editor the editor
     * @return current line text
     */
    @NotNull
    public static String getCurrentLine(@NotNull Editor editor) {
        int offset = editor.getCaretModel().getOffset();
        int lineStart = editor.getDocument().getLineStartOffset(
                editor.getDocument().getLineNumber(offset));
        int lineEnd = editor.getDocument().getLineEndOffset(
                editor.getDocument().getLineNumber(offset));
        return editor.getDocument().getText(new com.intellij.openapi.util.TextRange(lineStart, lineEnd));
    }

    /**
     * Extract service name and method name from cursor position.
     *
     * @param editor the editor
     * @param psiFile the psi file
     * @return array of [serviceName, methodName, requestType, responseType] or null
     */
    @Nullable
    public static String[] extractMethodSignature(@NotNull Editor editor, @NotNull PsiFile psiFile) {
        Matcher matcher = RPC_METHOD_PATTERN.matcher(getCurrentLine(editor));
        if (!matcher.find()) {
            return null;
        }

        String methodName = matcher.group(1);
        String requestType = matcher.group(2);
        String responseType = matcher.group(3);

        String serviceName = findServiceName(editor, psiFile);
        if (serviceName == null) {
            return null;
        }

        return new String[]{serviceName, methodName, requestType, responseType};
    }

    @NotNull
    public static String extractMethodComment(@NotNull Editor editor) {
        String line = getCurrentLine(editor);
        Matcher rpc = RPC_METHOD_PATTERN.matcher(line);
        if (!rpc.lookingAt()) {
            return "";
        }

        var document = editor.getDocument();
        int lineNumber = document.getLineNumber(editor.getCaretModel().getOffset());
        int lineStart = document.getLineStartOffset(lineNumber);
        Matcher leading = LEADING_RPC_COMMENT.matcher(document.getCharsSequence()).region(0, lineStart);
        if (leading.find()) {
            String comment = leading.group(1);
            boolean block = comment.startsWith("/*");
            String content = block ? comment.substring(2, comment.length() - 2) : comment;
            return content.lines()
                    .map(part -> part.strip().replaceFirst(block ? "^\\*" : "^//", "").strip())
                    .filter(part -> !part.isEmpty())
                    .collect(Collectors.joining("\n"));
        }
        Matcher trailing = TRAILING_RPC_COMMENT.matcher(line.substring(rpc.end()));
        return trailing.matches() ? trailing.group(1).strip() : "";
    }

    /**
     * Find the service name containing the current cursor position.
     *
     * @param editor the editor
     * @param psiFile the psi file
     * @return service name or null
     */
    @Nullable
    private static String findServiceName(@NotNull Editor editor, @NotNull PsiFile psiFile) {
        String text = psiFile.getText();
        int offset = editor.getCaretModel().getOffset();

        // Find the last service definition before cursor
        Matcher serviceMatcher = SERVICE_PATTERN.matcher(text);
        String lastServiceName = null;
        int lastServiceEnd = -1;

        while (serviceMatcher.find()) {
            if (serviceMatcher.start() < offset) {
                lastServiceName = serviceMatcher.group(1);
                lastServiceEnd = findMatchingBrace(text, serviceMatcher.end());
            }
        }

        // Check if cursor is within the service block
        if (lastServiceName != null && offset <= lastServiceEnd) {
            return lastServiceName;
        }

        return null;
    }

    /**
     * Find matching closing brace for an opening brace position.
     *
     * @param text the text
     * @param startPos position after opening brace
     * @return position of matching closing brace
     */
    private static int findMatchingBrace(String text, int startPos) {
        int depth = 1;
        for (int i = startPos; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return text.length();
    }

    /**
     * Parse request message type and extract field names with types.
     *
     * @param psiFile the proto file
     * @param messageTypeName the message type name to parse
     * @return list of [fieldName, fieldType, comment] entries
     */
    @NotNull
    public static List<String[]> parseMessageFields(@NotNull PsiFile psiFile, @NotNull String messageTypeName) {
        List<String[]> fields = new ArrayList<>();
        String text = psiFile.getText();

        // Find the message definition
        Pattern messageDefPattern = Pattern.compile(
                "\\s*message\\s+" + Pattern.quote(messageTypeName) + "\\s*\\{");
        Matcher messageMatcher = messageDefPattern.matcher(text);

        if (!messageMatcher.find()) {
            return fields;
        }

        int messageStart = messageMatcher.end();
        int messageEnd = findMatchingBrace(text, messageStart);
        String messageBody = text.substring(messageStart, messageEnd);

        // Parse fields
        String[] lines = messageBody.split("\n");
        String pendingComment = "";
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("//")) {
                pendingComment = (pendingComment + " " + trimmed.substring(2).trim()).trim();
                continue;
            }
            Matcher fieldMatcher = FIELD_PATTERN.matcher(line);
            if (fieldMatcher.find()) {
                String fieldType = fieldMatcher.group(1);
                String fieldName = fieldMatcher.group(2);
                int commentStart = line.indexOf("//", fieldMatcher.end());
                String comment = commentStart >= 0 ? line.substring(commentStart + 2).trim() : pendingComment;
                fields.add(new String[]{fieldName, fieldType, comment});
                pendingComment = "";
            }
        }

        return fields;
    }

    /**
     * Generate JSON body with default values based on proto field types.
     *
     * @param fields list of [fieldName, fieldType] pairs
     * @return JSON string
     */
    @NotNull
    public static String generateJsonBody(@NotNull List<String[]> fields) {
        return generateJsonBody(fields, false);
    }

    @NotNull
    static String generateJsonBody(@NotNull List<String[]> fields, boolean descriptions) {
        if (fields.isEmpty()) {
            return "{}";
        }

        StringBuilder json = new StringBuilder("{\n");
        for (int i = 0; i < fields.size(); i++) {
            String[] field = fields.get(i);
            String fieldName = field[0];
            String fieldType = field[1];
            String defaultValue = getDefaultValueForType(fieldType);

            if (descriptions && field.length > 2) {
                Json5ExampleRenderer.appendFieldComment(json, "  ", field[2]);
            }
            json.append("  \"").append(fieldName).append("\": ").append(defaultValue);
            if (i < fields.size() - 1) {
                json.append(",");
            }
            json.append("\n");
        }
        json.append("}");

        return json.toString();
    }

    /**
     * Get default value for a proto field type.
     *
     * @param fieldType the proto field type
     * @return default value as string
     */
    @NotNull
    static String getDefaultValueForType(@NotNull String fieldType) {
        String lowerType = fieldType.toLowerCase();

        // Numeric types
        if (lowerType.contains("int") || lowerType.contains("uint") ||
                lowerType.contains("sint") || lowerType.contains("fixed") ||
                lowerType.contains("sfixed") || "float".equals(lowerType) ||
                "double".equals(lowerType)) {
            return "0";
        }

        // Boolean
        if ("bool".equals(lowerType)) {
            return "false";
        }

        // String
        if ("string".equals(lowerType)) {
            return "\"\"";
        }

        // Bytes
        if ("bytes".equals(lowerType)) {
            return "\"\"";
        }

        // Enum (default is first value, typically 0)
        if (lowerType.contains("enum")) {
            return "0";
        }

        // Message types (nested objects)
        if (Character.isUpperCase(fieldType.charAt(0))) {
            return "{}";
        }

        // Default
        return "null";
    }
}
