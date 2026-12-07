package com.liuzhihang.doc.view.service.spring;

import com.intellij.codeInsight.AnnotationUtil;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.util.Computable;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiAnnotationMemberValue;
import com.intellij.psi.PsiArrayInitializerMemberValue;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiModifierList;
import com.intellij.psi.impl.java.stubs.index.JavaAnnotationIndex;
import com.intellij.psi.search.GlobalSearchScope;
import com.liuzhihang.doc.view.config.Settings;
import com.liuzhihang.doc.view.constant.SpringConstant;
import com.liuzhihang.doc.view.utils.CustomPsiUtils;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.liuzhihang.doc.view.constant.MethodConstant.DELETE;
import static com.liuzhihang.doc.view.constant.MethodConstant.GET;
import static com.liuzhihang.doc.view.constant.MethodConstant.PATCH;
import static com.liuzhihang.doc.view.constant.MethodConstant.POST;
import static com.liuzhihang.doc.view.constant.MethodConstant.PUT;

/** Discovers Spring endpoints and reads their HTTP mappings from source annotations. */
public final class SpringEndpoints {
    private SpringEndpoints() {
    }

    public static boolean isController(@NotNull PsiClass psiClass) {
        return ApplicationManager.getApplication().runReadAction((Computable<Boolean>) () ->
                AnnotationUtil.isAnnotated(psiClass, Settings.getInstance(psiClass.getProject())
                        .getContainClassAnnotationName(), 0));
    }

    public static boolean isHandler(@NotNull PsiMethod method) {
        return ApplicationManager.getApplication().runReadAction((Computable<Boolean>) () ->
                !method.isConstructor()
                        && CustomPsiUtils.hasModifierProperty(method, PsiModifier.PUBLIC)
                        && !CustomPsiUtils.hasModifierProperty(method, PsiModifier.STATIC)
                        && AnnotationUtil.isAnnotated(method, Settings.getInstance(method.getProject())
                                .getContainMethodAnnotationName(), 0));
    }

    public static List<PsiClass> findControllers(Module module) {
        var index = JavaAnnotationIndex.getInstance();
        var project = module.getProject();
        var scope = GlobalSearchScope.moduleScope(module);
        List<PsiClass> controllers = new ArrayList<>();
        for (String name : List.of("Controller", "RestController")) {
            for (PsiAnnotation annotation : index.getAnnotations(name, project, scope)) {
                ProgressManager.checkCanceled();
                if (annotation.getParent() instanceof PsiModifierList modifiers
                        && modifiers.getParent() instanceof PsiClass candidate && isController(candidate)) {
                    controllers.add(candidate);
                }
            }
        }
        return controllers;
    }

    @NotNull
    public static String httpMethod(PsiMethod method) {
        if (AnnotationUtil.isAnnotated(method, SpringConstant.GET_MAPPING, 0)) {
            return GET;
        }
        if (AnnotationUtil.isAnnotated(method, SpringConstant.POST_MAPPING, 0)) {
            return POST;
        }
        if (AnnotationUtil.isAnnotated(method, SpringConstant.PUT_MAPPING, 0)) {
            return PUT;
        }
        if (AnnotationUtil.isAnnotated(method, SpringConstant.DELETE_MAPPING, 0)) {
            return DELETE;
        }
        if (AnnotationUtil.isAnnotated(method, SpringConstant.PATCH_MAPPING, 0)) {
            return PATCH;
        }
        if (AnnotationUtil.isAnnotated(method, SpringConstant.REQUEST_MAPPING, 0)) {
            PsiAnnotation mapping = AnnotationUtil.findAnnotation(method, SpringConstant.REQUEST_MAPPING);
            String value = mapping == null ? null : AnnotationUtil.getStringAttributeValue(mapping, "method");
            if (value != null) {
                return value.toUpperCase(Locale.ROOT);
            }
        }
        return GET;
    }

    @NotNull
    public static String path(PsiClass controller, @NotNull PsiMethod method) {
        return classPath(controller) + methodPath(method);
    }

    @NotNull
    public static String classPath(PsiClass controller) {
        return mappingPath(AnnotationUtil.findAnnotation(controller, SpringConstant.REQUEST_MAPPING));
    }

    @NotNull
    public static String methodPath(PsiMethod method) {
        if (!AnnotationUtil.isAnnotated(method, SpringConstant.MAPPING_ANNOTATIONS, 0)) {
            return "";
        }
        return mappingPath(AnnotationUtil.findAnnotation(method, SpringConstant.MAPPING_ANNOTATIONS));
    }

    private static String mappingPath(PsiAnnotation annotation) {
        if (annotation == null) {
            return "";
        }
        String path = firstDeclaredPath(annotation, "value");
        if (path == null) {
            path = firstDeclaredPath(annotation, "path");
        }
        if (path == null) {
            return "";
        }
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        return path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private static String firstDeclaredPath(PsiAnnotation annotation, String attribute) {
        PsiAnnotationMemberValue value = annotation.findDeclaredAttributeValue(attribute);
        if (value instanceof PsiArrayInitializerMemberValue array) {
            PsiAnnotationMemberValue[] values = array.getInitializers();
            value = values.length == 0 ? null : values[0];
        }
        if (value == null) {
            return null;
        }
        Object evaluated = JavaPsiFacade.getInstance(annotation.getProject())
                .getConstantEvaluationHelper().computeConstantExpression(value);
        return evaluated instanceof String text ? text : null;
    }
}
