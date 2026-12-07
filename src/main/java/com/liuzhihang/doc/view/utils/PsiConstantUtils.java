package com.liuzhihang.doc.view.utils;

import com.intellij.openapi.project.IndexNotReadyException;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiExpression;
import com.intellij.psi.PsiPrimitiveType;
import com.intellij.psi.PsiType;
import com.intellij.psi.PsiVariable;
import com.intellij.psi.util.TypeConversionUtil;
import com.liuzhihang.doc.view.constant.FieldTypeConstant;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Evaluates Java constants from source or compiled PSI without loading user classes. */
public final class PsiConstantUtils {
    private PsiConstantUtils() {
    }

    @Nullable
    public static Object constantValue(@Nullable PsiElement expression) {
        if (!(expression instanceof PsiExpression)) {
            return null;
        }
        try {
            return JavaPsiFacade.getInstance(expression.getProject())
                    .getConstantEvaluationHelper().computeConstantExpression(expression);
        } catch (IndexNotReadyException ignored) {
            // Keep documentation available while IDEA is indexing.
            return null;
        }
    }

    /** Reads the scalar example used in request bodies and JSON field examples. */
    @Nullable
    public static Object initializerValue(@NotNull PsiVariable variable, PsiType type) {
        if (!(type instanceof PsiPrimitiveType) && !FieldTypeConstant.FIELD_TYPE.containsKey(type.getPresentableText())) {
            return null;
        }
        PsiExpression initializer = variable.getInitializer();
        if (initializer == null) {
            return null;
        }
        Object constant = constantValue(initializer);
        if (constant != null) {
            Object value = type instanceof PsiPrimitiveType ? TypeConversionUtil.computeCastTo(constant, type) : constant;
            // JSON cannot represent NaN or Infinity as a number.
            if ((value instanceof Double d && !Double.isFinite(d))
                    || (value instanceof Float f && !Float.isFinite(f))) {
                return initializer.getText();
            }
            return value;
        }
        String source = initializer.getText();
        if (StringUtils.isBlank(source)) {
            return null;
        }
        String text = Strings.CS.removeEnd(Strings.CS.removeStart(source, "\""), "\"");
        String typeName = type instanceof PsiPrimitiveType ? type.getCanonicalText() : type.getPresentableText();
        try {
            return switch (typeName) {
                case "int", "Integer" -> Integer.parseInt(text);
                case "long", "Long" -> Long.parseLong(text);
                case "double", "Double" -> Double.parseDouble(text);
                case "float", "Float" -> Float.parseFloat(text);
                case "boolean", "Boolean" -> Boolean.parseBoolean(text);
                case "short", "Short" -> Short.parseShort(text);
                case "byte", "Byte" -> Byte.parseByte(text);
                case "char", "Character" -> text.charAt(0);
                default -> text;
            };
        } catch (NumberFormatException ignored) {
            return text;
        }
    }

    @Nullable
    public static String expressionText(@Nullable PsiExpression expression) {
        if (expression == null) {
            return null;
        }
        Object value = constantValue(expression);
        return value != null ? String.valueOf(value) : Strings.CS.removeEnd(Strings.CS.removeStart(expression.getText(), "\""), "\"");
    }
}
