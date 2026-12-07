package com.liuzhihang.doc.view.integration.intellij.httpclient.spring;

import com.google.gson.JsonParser;
import com.intellij.testFramework.LightProjectDescriptor;
import com.liuzhihang.doc.view.integration.intellij.httpclient.core.JsonBodyNormalizer;
import com.intellij.httpClient.http.request.psi.HttpRequest;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.spring.mvc.request.SpringMergingMvcRequestMappingLineMarkerProvider;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import com.liuzhihang.doc.view.config.Settings;
import com.liuzhihang.doc.view.dto.SchemaNode;

import java.util.List;

public class SpringJson5GutterTest extends LightJavaCodeInsightFixtureTestCase {
    @Override
    protected LightProjectDescriptor getProjectDescriptor() {
        return JAVA_21;
    }

    public void testProviderPrecedesSpringWebAndHonorsProjectSetting() {
        var providers = SpringMergingMvcRequestMappingLineMarkerProvider.EP_NAME.getExtensionList();
        var names = providers.stream().map(p -> p.getClass().getSimpleName()).toList();
        int ours = names.indexOf("SpringJson5GutterProvider");
        assertTrue(names.toString(), ours >= 0 && names.indexOf("SpringWebOpenInHttpClientLineMarkerProvider") > ours);
        var settings = Settings.getInstance(getProject());
        boolean previous = settings.isGeneratedRequestJson5();
        try {
            assertTrue(new Settings().isGeneratedRequestJson5());
            settings.setGeneratedRequestJson5(false);
            assertFalse(providers.get(ours).isAvailable(getProject()));
            settings.setGeneratedRequestJson5(true);
            assertTrue(providers.get(ours).isAvailable(getProject()));
        } finally {
            settings.setGeneratedRequestJson5(previous);
        }
    }

    public void testSourceCommentsOnArrayElementsUseTheGeneratedPropertyName() {
        var controller = myFixture.addClass("""
                package shop;
                public class Seller {
                    public static class Coupon { /** 模板编号 */ public long templateId; }
                    public void save(Coupon[] coupons) {}
                }
                """);
        var parameter = controller.findMethodsByName("save", false)[0].getParameterList().getParameters()[0];
        var model = GeneratedJson5Body.from(parameter);
        myFixture.configureByText("generated-requests.http",
                "POST /coupon\nContent-Type: application/json\n\n[{\"templateId\":42}]");
        var req = PsiTreeUtil.findChildOfType(myFixture.getFile(), HttpRequest.class);
        WriteCommandAction.runWriteCommandAction(getProject(),
                () -> model.populate(List.of(req), myFixture.getEditor()));
        String result = myFixture.getFile().getText();
        assertTrue(result, result.contains("// 模板编号"));
        assertTrue(result, result.contains("\"templateId\":42"));

        String headers = "POST /coupon\nContent-Type: application/json\n\n";
        myFixture.configureByText("generated-requests.http", headers + "[]");
        var empty = PsiTreeUtil.findChildOfType(myFixture.getFile(), HttpRequest.class);
        WriteCommandAction.runWriteCommandAction(getProject(), () -> model.populate(List.of(empty), myFixture.getEditor()));
        String expanded = myFixture.getFile().getText().substring(headers.length());
        assertTrue(expanded, expanded.contains("// 模板编号"));
        assertEquals(1, JsonParser.parseString(JsonBodyNormalizer.normalize(expanded)).getAsJsonArray().size());
    }

    public void testExpandsNativeEmptyContainersFromNestedRequestDto() {
        var controller = myFixture.addClass("""
                package shop;
                public class CouponController {
                    static class Discount { /** 折扣金额 */ public int amount = 12; }
                    static class Rule { public Discount discount; }
                    static class Coupon { public long id; public Rule rule; public java.util.List<Rule> rules; }
                    public void save(Coupon coupon) {}
                }
                """);
        var parameter = controller.findMethodsByName("save", false)[0].getParameterList().getParameters()[0];
        var model = GeneratedJson5Body.from(parameter);
        String headers = "POST /coupon\nContent-Type: application/json\n\n";
        myFixture.configureByText("generated-requests.http", headers + "{\"id\":42,\"rule\":{},\"rules\":[]}");
        var request = PsiTreeUtil.findChildOfType(myFixture.getFile(), HttpRequest.class);
        WriteCommandAction.runWriteCommandAction(getProject(),
                () -> model.populate(List.of(request), myFixture.getEditor()));
        String body = myFixture.getFile().getText().substring(headers.length());
        assertTrue(body, body.contains("// 折扣金额"));
        var json = JsonParser.parseString(JsonBodyNormalizer.normalize(body)).getAsJsonObject();
        assertEquals(42, json.get("id").getAsInt());
        assertEquals(12, json.getAsJsonObject("rule").getAsJsonObject("discount").get("amount").getAsInt());
        assertEquals(body + " (example: " + model.example() + ")", 1, json.getAsJsonArray("rules").size());
        assertEquals(json.get("rule"), json.getAsJsonArray("rules").get(0));
    }

    public void testOnlyGeneratedJsonBodyGetsSourceComments() {
        String existing = "POST /previous\nContent-Type: application/json\n\n{\"id\":5}\n\n###\n";
        String headers = "POST /coupon\nX-Env: {{env}}\nContent-Type: application/json\n\n";
        String plain = "\n\n###\nPOST /plain\nContent-Type: text/plain\n\nplain\n";
        myFixture.configureByText("generated-requests.http", existing + headers + "{\"id\":42}" + plain);
        var requests = List.copyOf(PsiTreeUtil.findChildrenOfType(myFixture.getFile(), HttpRequest.class));
        assertEquals(3, requests.size());
        var root = new SchemaNode();
        var id = new SchemaNode();
        id.setName("id");
        id.setDesc("优惠券编号");
        root.getChildList().add(id);
        WriteCommandAction.runWriteCommandAction(getProject(),
                () -> new GeneratedJson5Body(root, null).populate(requests.subList(1, 3), myFixture.getEditor()));
        String actual = myFixture.getFile().getText();
        assertTrue(actual, actual.startsWith(existing + headers));
        assertTrue(actual, actual.contains("// 优惠券编号\n  \"id\":42"));
        assertTrue(actual, actual.endsWith(plain));
    }
}
