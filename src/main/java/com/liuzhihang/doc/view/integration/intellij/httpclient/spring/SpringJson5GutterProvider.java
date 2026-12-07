package com.liuzhihang.doc.view.integration.intellij.httpclient.spring;

import com.intellij.codeInsight.daemon.RelatedItemLineMarkerInfo;
import com.intellij.httpClient.actions.generation.LazyHttpRequestUrlsGenerationRequests;
import com.intellij.httpClient.http.request.microservices.HttpRequestMicroservicesUtil;
import com.intellij.httpClient.http.request.microservices.OpenInHttpClientLineMarkerBuilder;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.spring.SpringApiIcons;
import com.intellij.spring.gutter.groups.SpringGutterIconBuilder;
import com.intellij.spring.mvc.SpringMvcBundle;
import com.intellij.spring.mvc.navigation.requests.rest.UrlPathContextUtilsKt;
import com.intellij.spring.mvc.request.SpringMergingMvcRequestMappingLineMarkerProvider;
import com.liuzhihang.doc.view.config.Settings;
import com.liuzhihang.doc.view.utils.SpringPsiUtils;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/** Participates in Spring Web's existing, first-applicable-provider gutter group. */
public final class SpringJson5GutterProvider implements SpringMergingMvcRequestMappingLineMarkerProvider {
    @Override
    public boolean isAvailable(@NotNull Project project) {
        return Settings.getInstance(project).isGeneratedRequestJson5();
    }

    @Override
    public boolean collectLineMarkers(@NotNull PsiElement element,
            @NotNull Collection<? super RelatedItemLineMarkerInfo<PsiElement>> result) {
        if (!(element instanceof PsiIdentifier) || !(element.getParent() instanceof PsiMethod method)
                || method.getNameIdentifier() != element) return false;
        var body = SpringPsiUtils.requestBodyParam(method);
        if (body == null) return false;
        Project project = element.getProject();
        var context = UrlPathContextUtilsKt.findUrlPathContext(project, method);
        if (context == null || context.isEmpty()) return false;
        var requests = new LazyHttpRequestUrlsGenerationRequests(
                () -> HttpRequestMicroservicesUtil.generationRequestsFromUrlPathContext(project, context));
        var nativeMarker = OpenInHttpClientLineMarkerBuilder.Companion.fromGenerationRequest(project, requests);
        var source = SmartPointerManager.createPointer(body);
        String title = SpringMvcBundle.message("request.mapping.gutter.open.in.http.name");
        var marker = SpringGutterIconBuilder.CustomNavigationHandlerBuilder.<PsiElement>createBuilder(
                SpringApiIcons.Gutter.RequestMapping, title,
                (event, target) -> project.getService(SpringJson5Generation.class).open(source, requests,
                        () -> nativeMarker.navigationHandler().navigate(event, target)),
                nativeMarker.relatedItemsProvider().<PsiElement>asFunction()::fun).withElementPresentation(title);
        marker.setTarget(element);
        result.add(marker.createSpringRelatedMergeableLineMarkerInfo(element));
        return true;
    }
}
