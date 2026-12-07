package com.liuzhihang.doc.view.contract;

import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;
import com.liuzhihang.doc.view.DocViewBundle;
import com.liuzhihang.doc.view.dto.SchemaNode;
import com.liuzhihang.doc.view.dto.CodeDocument;
import com.liuzhihang.doc.view.dto.DocumentTemplateModel;
import com.liuzhihang.doc.view.dto.RequestParameter;
import com.liuzhihang.doc.view.enums.FrameworkEnum;
import com.liuzhihang.doc.view.utils.VelocityUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Executes the copyable guide text, rather than a second copy of its templates. */
public final class TemplateGuideExamplesTest extends LightJavaCodeInsightFixtureTestCase {
    private String guide;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        guide = Files.readString(Path.of("docs/user-guide/templates.md"));
    }

    public void testDocumentedDefaultsMatchBundledTemplates() {
        assertEquals(DocViewBundle.message("template.spring.init").stripTrailing(),
                snippetAfter("**Spring / Feign**"));
        assertEquals(DocViewBundle.message("template.dubbo.init").stripTrailing(),
                snippetAfter("**Dubbo**"));
        assertEquals(DocViewBundle.message("template.pojo.init").stripTrailing(),
                snippetAfter("**POJO / record / Proto message**"));
    }

    public void testTitleAndParamExamplesUseTheDocumentedInput() {
        CodeDocument doc = sample();
        DocumentTemplateModel data = new DocumentTemplateModel(getProject(), doc);
        assertEquals("# 查询用户", VelocityUtils.render(snippetAfter("## 示例一："), data).strip());
        String table = VelocityUtils.render(snippetAfter("## 示例二："), data);
        assertTrue(table, table.contains("|id|String|用户编号|"));
        assertFalse(table, table.contains("${"));
    }

    public void testRecursiveMacroIncludesChildrenAndStopsAtEmptyLists() {
        CodeDocument doc = sample();
        SchemaNode profile = body("profile", "Profile", true, "用户资料");
        SchemaNode address = body("address", "Address", false, "地址");
        address.getChildList().add(body("city", "String", true, "城市"));
        profile.getChildList().add(address);
        profile.getChildList().add(body("enabled", "Boolean", false, "启用状态"));
        doc.getReqBody().setChildList(List.of(profile));
        String table = VelocityUtils.render(snippetAfter("下面是可选的递归宏示例"),
                new DocumentTemplateModel(getProject(), doc));
        assertTrue(table, table.contains("profile|Profile|是|"));
        assertTrue(table, table.contains("address|Address| 否|"));
        assertTrue(table, table.contains("city|String|是|"));
        assertTrue(table, table.contains("enabled|Boolean| 否|"));
        assertEquals(table, 1, occurrences(table, "city|String|"));
        assertFalse(table, table.contains("$"));

        doc.getReqBody().setChildList(List.of());
        String empty = VelocityUtils.render(snippetAfter("下面是可选的递归宏示例"),
                new DocumentTemplateModel(getProject(), doc));
        assertFalse(empty, empty.contains("Profile"));
        assertTrue(empty, empty.contains("|参数名|类型|必填|示例|描述|"));
    }

    public void testForkJson5AndCurlExampleRendersActualDocumentVariables() {
        CodeDocument doc = sample();
        doc.setPath("/users");
        doc.setMethod("GET");
        SchemaNode name = body("displayName", "String", true, "显示名称");
        name.setExample("sample");
        doc.getReqBody().setChildList(List.of(name));
        SchemaNode count = body("count", "Integer", false, "结果数量");
        count.setExample("7");
        doc.getRespBody().setChildList(List.of(count));
        String markdown = VelocityUtils.render(snippetAfter("## 示例三："), new DocumentTemplateModel(getProject(), doc));
        assertTrue(markdown, markdown.contains("\"displayName\": \"sample\""));
        assertTrue(markdown, markdown.contains("\"count\": 7"));
        assertTrue(markdown, markdown.contains("```json5"));
        assertTrue(markdown, markdown.contains("```bash\ncurl -X GET"));
        assertTrue(markdown, markdown.contains("/users?id="));
        assertFalse(markdown, markdown.contains("${DocView."));
    }

    private String snippetAfter(String heading) {
        int start = guide.indexOf(heading);
        assertTrue("Missing guide section: " + heading, start >= 0);
        StringBuilder code = new StringBuilder();
        boolean found = false;
        for (String line : guide.substring(start).split("\n", -1)) {
            if (line.startsWith("    ")) {
                found = true;
                code.append(line.substring(4)).append('\n');
            } else if (found && line.isBlank()) {
                code.append('\n');
            } else if (found) {
                break;
            }
        }
        assertTrue("Missing copyable snippet: " + heading, found);
        return code.toString().stripTrailing();
    }

    private static CodeDocument sample() {
        CodeDocument doc = new CodeDocument("查询用户");
        doc.setType(FrameworkEnum.SPRING);
        RequestParameter param = new RequestParameter();
        param.setName("id");
        param.setType("String");
        param.setRequired(true);
        param.setDesc("用户编号");
        doc.setReqParamList(List.of(param));
        return doc;
    }

    private static SchemaNode body(String name, String type, boolean required, String description) {
        SchemaNode body = new SchemaNode();
        body.setName(name);
        body.setType(type);
        body.setRequired(required);
        body.setDesc(description);
        return body;
    }

    private static int occurrences(String text, String needle) {
        return (text.length() - text.replace(needle, "").length()) / needle.length();
    }
}
