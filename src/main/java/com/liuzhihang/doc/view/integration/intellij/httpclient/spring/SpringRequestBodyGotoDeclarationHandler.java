package com.liuzhihang.doc.view.integration.intellij.httpclient.spring;

import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler;
import com.intellij.httpClient.http.request.microservices.RestClientM8SJsonSchemaProviderKt;
import com.intellij.json.psi.JsonArray;
import com.intellij.json.psi.JsonFile;
import com.intellij.json.psi.JsonProperty;
import com.intellij.microservices.url.references.UrlPathReference;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtil;
import com.intellij.psi.util.TypeConversionUtil;
import com.liuzhihang.doc.view.constant.JsonPropertyConstant;
import com.liuzhihang.doc.view.integration.intellij.httpclient.HttpJsonBodies;
import com.liuzhihang.doc.view.utils.DocViewUtils;
import com.liuzhihang.doc.view.utils.PsiConstantUtils;
import com.liuzhihang.doc.view.utils.SpringPsiUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Follows HTTP Client's endpoint resolution before resolving properties in its injected JSON body. */
public final class SpringRequestBodyGotoDeclarationHandler implements GotoDeclarationHandler {
    @Override
    public PsiElement[] getGotoDeclarationTargets(PsiElement source, int offset, Editor editor) {
        if (source == null || !(source.getContainingFile() instanceof JsonFile file)) {
            return null;
        }
        var property = PsiTreeUtil.getParentOfType(source, JsonProperty.class, false);
        if (property == null || !PsiTreeUtil.isAncestor(property.getNameElement(), source, false)) {
            return null;
        }
        var request = RestClientM8SJsonSchemaProviderKt.getHttpRequestByInjectedBodyFile(file);
        if (!HttpJsonBodies.isSupported(request) || DumbService.isDumb(file.getProject())) {
            return null;
        }
        var url = request.getRequestTarget();
        if (url == null) {
            return null;
        }

        var path = new ArrayList<PsiElement>();
        for (PsiElement element = property; element != file; element = element.getParent()) {
            if (element instanceof JsonProperty || element instanceof JsonArray) {
                path.add(element);
            }
        }

        var targets = new LinkedHashSet<PsiElement>();
        for (var reference : url.getReferences()) {
            if (!(reference instanceof UrlPathReference route) || !route.isAtEnd()) {
                continue;
            }
            for (var endpoint : route.getUnifiedPomTarget().getResolvedTargets()) {
                ProgressManager.checkCanceled();
                var method = PsiTreeUtil.getParentOfType(endpoint.resolveToPsiElement(), PsiMethod.class, false);
                if (method == null) {
                    continue;
                }
                var body = SpringPsiUtils.requestBodyParam(method);
                if (body != null) {
                    var target = resolveProperty(body.getType(), path);
                    if (target != null) {
                        targets.add(target);
                    }
                }
            }
        }
        return targets.isEmpty() ? null : targets.toArray(PsiElement.EMPTY_ARRAY);
    }

    private static PsiElement resolveProperty(PsiType type, List<PsiElement> path) {
        for (int i = path.size() - 1; i >= 0 && type != null; i--) {
            if (path.get(i) instanceof JsonArray) {
                type = type instanceof PsiArrayType array ? array.getComponentType()
                        : PsiUtil.substituteTypeParameter(type, CommonClassNames.JAVA_LANG_ITERABLE, 0, false);
                continue;
            }
            if (!(type instanceof PsiClassType classType)) {
                return null;
            }
            var resolved = classType.resolveGenerics();
            var owner = resolved.getElement();
            if (owner == null) {
                return null;
            }
            var mapValue = PsiUtil.substituteTypeParameter(type, CommonClassNames.JAVA_UTIL_MAP, 1, false);
            if (mapValue != null) {
                // A JSON map key is data. A property inside the map value may still have a declaration.
                type = mapValue;
                continue;
            }
            var member = findMember(owner, ((JsonProperty) path.get(i)).getName());
            if (i == 0 || member == null) {
                return member;
            }
            var declaringClass = ((PsiMember) member).getContainingClass();
            if (declaringClass == null) {
                return null;
            }
            var substitutor = TypeConversionUtil.getSuperClassSubstitutor(declaringClass, owner, resolved.getSubstitutor());
            type = substitutor.substitute(member.getType());
        }
        return null;
    }

    private static PsiVariable findMember(PsiClass owner, String name) {
        if (owner.isRecord()) {
            for (var component : owner.getRecordComponents()) {
                if (matchesName(component, name, DocViewUtils.fieldName(component, false))) {
                    return component;
                }
            }
            return null;
        }
        for (var field : owner.getAllFields()) {
            ProgressManager.checkCanceled();
            if (!DocViewUtils.isExcludeField(field, false)
                    && matchesName(field, name, DocViewUtils.fieldName(field, false))) {
                return field;
            }
        }
        return null;
    }

    private static boolean matchesName(PsiVariable member, String name, String projectedName) {
        var annotation = member.getAnnotation(JsonPropertyConstant.JSON_PROPERTY);
        if (annotation != null && PsiConstantUtils.constantValue(annotation.findAttributeValue("value"))
                instanceof String explicitName && !explicitName.isEmpty()) {
            return name.equals(explicitName);
        }
        return name.equals(projectedName) || name.equals(member.getName());
    }
}
