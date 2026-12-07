package com.liuzhihang.doc.view.contract;

import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiMethod;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.dto.DocumentTemplateModel;
import com.liuzhihang.doc.view.dto.RequestParameter;
import com.liuzhihang.doc.view.enums.FrameworkEnum;
import com.liuzhihang.doc.view.service.DtoSchemaCacheService;
import com.liuzhihang.doc.view.service.impl.DubboDocViewServiceImpl;
import com.liuzhihang.doc.view.service.impl.SpringDocViewServiceImpl;
import com.liuzhihang.doc.view.testsupport.AnnotationStubs;
import com.liuzhihang.doc.view.utils.VelocityUtils;

import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

/** Issue #89: method and field Javadoc metadata must reach generated Markdown. */
public final class SinceVersionContractTest extends LightJavaCodeInsightFixtureTestCase {
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        AnnotationStubs.installSpringWeb(myFixture);
        myFixture.addClass("""
                package org.springframework.web.bind.annotation;
                public @interface PostMapping { String[] value() default {}; }
                """);
        myFixture.addClass("""
                package org.springframework.web.bind.annotation;
                public @interface RequestBody {}
                """);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            DtoSchemaCacheService.getInstance(getProject()).clear();
        } finally {
            super.tearDown();
        }
    }

    public void testSpringMethodMetadataReachesDefaultsAndCustomTemplate() {
        PsiClass controller = myFixture.addClass("""
                package example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class VersionedController {
                    /**
                     * Query user.
                     * @param id User identifier
                     * @since 2024-12-01
                     * @version 2.1
                     */
                    @GetMapping("/users")
                    public void find(@RequestParam String id) {}
                }
                """);
        CodeDocument doc = spring(controller, "find");
        assertEquals("2024-12-01", doc.getReqParamList().get(0).getSince());
        assertEquals("2.1", doc.getReqParamList().get(0).getVersion());
        assertEquals("2024-12-01|2.1", customMetadata(doc));
        assertDefaultTablesAndOptionalVersionSections(doc, "template.spring.init", "2024-12-01", "2.1");
    }

    public void testRequestAndResponseFieldsKeepOwnMetadataAcrossCacheHits() {
        installPayload();
        PsiClass controller = myFixture.addClass("""
                package example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class PayloadController {
                    /**
                     * Save payload.
                     * @since method-date
                     * @version method-version
                     */
                    @PostMapping("/payload")
                    public Payload save(@RequestBody Payload payload) { return payload; }
                }
                """);
        for (int attempt = 0; attempt < 2; attempt++) {
            CodeDocument doc = spring(controller, "save");
            assertFieldMetadata(doc.getReqBody(), "name", "2024-10-02", "1.5");
            assertFieldMetadata(doc.getRespBody(), "name", "2024-10-02", "1.5");
            DocumentTemplateModel data = new DocumentTemplateModel(getProject(), doc);
            assertTrue(data.getRequestBody(), data.getRequestBody().contains("|2024-10-02-1.5|"));
            assertTrue(data.getResponseParam(), data.getResponseParam().contains("|2024-10-02-1.5|"));
            assertEquals("method-date|method-version", customMetadata(doc));
        }
    }

    public void testQueryEntityFieldsExposeTheirOwnTags() {
        installPayload();
        PsiClass controller = myFixture.addClass("""
                package example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class QueryController {
                    @GetMapping("/search")
                    public void find(Payload query) {}
                }
                """);
        CodeDocument doc = spring(controller, "find");
        RequestParameter field = doc.getReqParamList().stream()
                .filter(param -> "name".equals(param.getName())).findFirst().orElseThrow();
        assertEquals("2024-10-02", field.getSince());
        assertEquals("1.5", field.getVersion());
        assertTrue(new DocumentTemplateModel(getProject(), doc).getRequestParam().contains("|2024-10-02-1.5|"));
    }

    public void testMultilineMetadataPreservesWordsWithoutCommentMarkers() {
        myFixture.addClass("""
                package example;
                public class MultilinePayload {
                    /**
                     * Display name.
                     * @since 2024-10-02
                     *        public beta
                     * @version 1.5
                     *          stable release
                     */
                    public String name;
                }
                """);
        PsiClass controller = myFixture.addClass("""
                package example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class MultilineController {
                    /**
                     * Query payload.
                     * @param id User identifier
                     * @since 2025-01-01
                     *        public beta
                     * @version 2.0
                     *          stable release
                     */
                    @GetMapping("/multiline")
                    public MultilinePayload find(@RequestParam String id) { return null; }
                }
                """);

        CodeDocument doc = spring(controller, "find");
        assertEquals("2025-01-01 public beta|2.0 stable release", customMetadata(doc));
        assertEquals("2025-01-01 public beta", doc.getReqParamList().get(0).getSince());
        assertEquals("2.0 stable release", doc.getReqParamList().get(0).getVersion());
        assertFieldMetadata(doc.getRespBody(), "name", "2024-10-02 public beta", "1.5 stable release");
        String table = new DocumentTemplateModel(getProject(), doc).getResponseParam();
        assertTrue(table, table.contains("|2024-10-02 public beta-1.5 stable release|"));
    }

    public void testDubboMultilineMethodMetadataMatchesScalarParameterMetadata() {
        PsiClass service = myFixture.addClass("""
                package example;
                public interface MultilineService {
                    /**
                     * Query user.
                     * @param id User identifier
                     * @since 2025-01-01
                     *        public beta
                     * @version 2.0
                     *          stable release
                     */
                    void find(String id);
                }
                """);
        CodeDocument doc = new DubboDocViewServiceImpl().buildClassMethodDoc(service,
                service.findMethodsByName("find", false)[0]);
        assertEquals("2025-01-01 public beta|2.0 stable release", customMetadata(doc));
        assertFieldMetadata(doc.getReqBody(), "id", "2025-01-01 public beta", "2.0 stable release");
    }

    public void testDubboMethodParametersAndEntityFieldsExposeTags() {
        installPayload();
        PsiClass service = myFixture.addClass("""
                package example;
                public interface VersionedService {
                    /**
                     * Query payload.
                     * @param id User identifier
                     * @param payload Query fields
                     * @since 2025-02-01
                     * @version 3.0
                     */
                    Payload query(String id, Payload payload);
                }
                """);
        PsiMethod method = service.findMethodsByName("query", false)[0];
        for (int attempt = 0; attempt < 2; attempt++) {
            CodeDocument doc = new DubboDocViewServiceImpl().buildClassMethodDoc(service, method);
            assertEquals("2025-02-01|3.0", customMetadata(doc));
            assertFieldMetadata(doc.getReqBody(), "id", "2025-02-01", "3.0");
            assertFieldMetadata(child(doc.getReqBody(), "payload"), "name", "2024-10-02", "1.5");
            assertFieldMetadata(doc.getRespBody(), "name", "2024-10-02", "1.5");
            assertDefaultTablesAndOptionalVersionSections(doc, "template.dubbo.init", "2025-02-01", "3.0");
        }
    }

    public void testAbsentMethodTagsDoNotInheritClassTagsOrCreateEmptySections() {
        PsiClass controller = myFixture.addClass("""
                package example;
                import org.springframework.web.bind.annotation.*;
                /**
                 * @since class-date
                 * @version class-version
                 */
                @RestController
                public class UnversionedController {
                    @GetMapping("/plain")
                    public void plain() {}
                }
                """);
        CodeDocument doc = spring(controller, "plain");
        assertEquals("|", customMetadata(doc));
        for (Locale locale : List.of(Locale.ENGLISH, Locale.SIMPLIFIED_CHINESE)) {
            String markdown = VelocityUtils.render(bundle(locale).getString("template.spring.init"),
                    new DocumentTemplateModel(getProject(), doc));
            assertFalse(markdown, markdown.contains("生效时间"));
            assertFalse(markdown, markdown.contains("接口版本"));
            assertFalse(markdown, markdown.contains("class-date"));
            assertFalse(markdown, markdown.contains("${DocView.since}"));
            assertFalse(markdown, markdown.contains("${DocView.version}"));
        }
    }

    public void testDescriptionsMentioningTagNamesAreNotErased() {
        CodeDocument doc = new CodeDocument("Tags in text");
        doc.setType(FrameworkEnum.SPRING);
        RequestParameter param = new RequestParameter();
        param.setName("query");
        param.setType("String");
        param.setRequired(false);
        param.setDesc("Search literal @since text");
        param.setSince("param-date");
        param.setVersion("param-version");
        doc.setReqParamList(List.of(param));
        SchemaNode field = new SchemaNode();
        field.setName("content");
        field.setType("String");
        field.setRequired(false);
        field.setDesc("Preserve literal @version text");
        field.setSince("field-date");
        field.setVersion("field-version");
        doc.getRespBody().getChildList().add(field);

        DocumentTemplateModel data = new DocumentTemplateModel(getProject(), doc);
        assertTrue(data.getRequestParam(), data.getRequestParam().contains("Search literal @since text"));
        assertTrue(data.getRequestParam(), data.getRequestParam().contains("|param-date-param-version|"));
        assertTrue(data.getResponseParam(), data.getResponseParam().contains("Preserve literal @version text"));
        assertTrue(data.getResponseParam(), data.getResponseParam().contains("|field-date-field-version|"));
    }

    private void installPayload() {
        myFixture.addClass("""
                package example;
                public class Payload {
                    /**
                     * Display name.
                     * @since 2024-10-02
                     * @version 1.5
                     */
                    public String name;
                }
                """);
    }

    private CodeDocument spring(PsiClass controller, String methodName) {
        return new SpringDocViewServiceImpl().buildClassMethodDoc(controller,
                controller.findMethodsByName(methodName, false)[0]);
    }

    private String customMetadata(CodeDocument doc) {
        return VelocityUtils.render("${DocView.since}|${DocView.version}", new DocumentTemplateModel(getProject(), doc));
    }

    private void assertDefaultTablesAndOptionalVersionSections(CodeDocument doc, String key, String since, String version) {
        String template = bundle(Locale.ROOT).getString(key);
        DocumentTemplateModel data = new DocumentTemplateModel(getProject(), doc);
        String defaults = VelocityUtils.render(template, data);
        assertTrue("Fork defaults keep parameter version columns", defaults.contains("|" + since + "-" + version + "|"));
        assertFalse("Existing fork defaults are not silently rewritten", defaults.contains("**生效时间:**"));
        assertFalse("Existing fork defaults are not silently rewritten", defaults.contains("**接口版本:**"));
        String optionalSections = template
                + "#if($DocView.since != \"\")**生效时间:**\n\n${DocView.since}\n#end"
                + "#if($DocView.version != \"\")**接口版本:**\n\n${DocView.version}\n#end";
        String markdown = VelocityUtils.render(optionalSections, data);
        assertTrue(markdown, markdown.contains("**生效时间:**\n\n" + since));
        assertTrue(markdown, markdown.contains("**接口版本:**\n\n" + version));
    }

    private ResourceBundle bundle(Locale locale) {
        return ResourceBundle.getBundle("messages.DocViewBundle", locale, getClass().getClassLoader());
    }

    private static SchemaNode child(SchemaNode parent, String name) {
        return parent.getChildList().stream().filter(body -> name.equals(body.getName())).findFirst().orElseThrow();
    }

    private static void assertFieldMetadata(SchemaNode parent, String name, String since, String version) {
        SchemaNode field = child(parent, name);
        assertEquals(since, field.getSince());
        assertEquals(version, field.getVersion());
    }
}
