package com.liuzhihang.doc.view.integration.intellij.httpclient.spring;

import com.intellij.codeInsight.navigation.actions.GotoDeclarationAction;
import com.intellij.codeInsight.navigation.actions.GotoDeclarationOrUsageHandler2;
import com.intellij.microservices.url.Authority;
import com.intellij.microservices.url.UrlPath;
import com.intellij.microservices.url.UrlResolveRequest;
import com.intellij.microservices.url.UrlResolver;
import com.intellij.microservices.url.UrlResolverFactory;
import com.intellij.microservices.url.UrlTargetInfo;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiMethod;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;

import java.util.List;
import java.util.Set;

public class SpringRequestBodyNavigationTest extends LightJavaCodeInsightFixtureTestCase {
    private static final String HEADERS =
            "POST {{orders}}/order/c/list?expand=true\nContent-Type: application/json\n\n";

    @Override
    protected LightProjectDescriptor getProjectDescriptor() {
        return JAVA_21;
    }

    public void testJumpsToNestedJson5KeyThroughTheNativeUrlReference() {
        var controller = fixtureController();
        myFixture.configureByText("orders.http", """
                POST /unrelated
                Content-Type: application/json

                {"pagination":{}}

                ###
                """ + HEADERS + "{pagination: [{/* JSON5 */ 'page_<caret>size': 20,}],}");
        assertTarget(controller.findInnerClassByName("Page", false).getRecordComponents()[0]);
    }

    public void testJumpsToTopLevelFieldInPlainJson() {
        var controller = fixtureController();
        myFixture.configureByText("orders.http", HEADERS + "{\"pagin<caret>ation\": []}");
        assertTarget(controller.findInnerClassByName("Envelope", false).findFieldByName("pagination", false));
    }

    public void testCommandClickNavigatesToAnExplicitlyNamedFieldInANestedObject() {
        var controller = fixtureController();
        myFixture.configureByText("orders.rest", HEADERS + "{\"other\":{\"item-<caret>code\":\"ABC\"}}");
        assertTarget(controller.findInnerClassByName("Page", false).getRecordComponents()[1]);
        assertEquals(GotoDeclarationOrUsageHandler2.GTDUOutcome.GTD,
                GotoDeclarationOrUsageHandler2.Companion.testGTDUOutcomeInNonBlockingReadAction(
                        myFixture.getEditor(), myFixture.getFile(), myFixture.getCaretOffset()));
    }

    public void testLeavesValuesAndUnmatchedRoutesAlone() {
        var controller = fixtureController();
        myFixture.configureByText("value.http", HEADERS + "{\"pagination\": \"page_<caret>size\"}");
        assertFalse(List.of(targets()).contains(controller.findInnerClassByName("Envelope", false)
                .findFieldByName("pagination", false)));

        myFixture.configureByText("wrong-method.http", HEADERS.replace("POST ", "PUT ") + "{pagin<caret>ation: []}");
        assertFalse(List.of(targets()).contains(controller.findInnerClassByName("Envelope", false)
                .findFieldByName("pagination", false)));
    }

    private PsiClass fixtureController() {
        myFixture.addClass("package org.springframework.web.bind.annotation; public @interface RequestBody {}");
        myFixture.addClass("""
                package com.fasterxml.jackson.annotation;
                public @interface JsonProperty { String value(); }
                """);
        var controller = myFixture.addClass("""
                package shop;
                import com.fasterxml.jackson.annotation.JsonProperty;
                import org.springframework.web.bind.annotation.RequestBody;
                public class OrderController {
                    public record Page(int pageSize, @JsonProperty("item-code") String itemCode) {}
                    public static class Envelope<T> { public java.util.List<T> pagination; }
                    public static class Query extends Envelope<Page> {
                        public Page other;
                        public int pageSize;
                    }
                    public void list(@RequestBody Query body) {}
                }
                """);
        registerRoute(controller.findMethodsByName("list", false)[0]);
        return controller;
    }

    private void registerRoute(PsiMethod method) {
        UrlPath path = UrlPath.fromExactString("/order/c/list");
        List<String> schemes = List.of("http://", "https://");
        UrlTargetInfo endpoint = new UrlTargetInfo() {
            @Override public List<String> getSchemes() { return schemes; }
            @Override public List<Authority> getAuthorities() { return List.of(); }
            @Override public UrlPath getPath() { return path; }
            @Override public Set<String> getMethods() { return Set.of("POST"); }
            @Override public PsiElement resolveToPsiElement() { return method; }
        };
        // Supply an indexed endpoint while exercising the real HTTP PSI and navigation pipeline.
        UrlResolverFactory.EP_NAME.getPoint().registerExtension(project -> new UrlResolver() {
            @Override public List<String> getSupportedSchemes() { return schemes; }
            @Override public Iterable<UrlTargetInfo> getVariants() { return List.of(endpoint); }
            @Override public Iterable<UrlTargetInfo> resolve(UrlResolveRequest request) {
                return "POST".equals(request.getMethod()) && path.isCompatibleWith(request.getPath())
                        ? List.of(endpoint) : List.of();
            }
        }, getTestRootDisposable());
    }

    private void assertTarget(PsiElement target) {
        assertNotNull(target);
        assertOrderedEquals(List.of(targets()), target);
    }

    private PsiElement[] targets() {
        return GotoDeclarationAction.findAllTargetElements(getProject(), myFixture.getEditor(), myFixture.getCaretOffset());
    }
}
