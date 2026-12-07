package com.liuzhihang.doc.view.integration.intellij.mcp;

import com.google.gson.JsonObject;
import com.intellij.mcpserver.McpTool;
import com.intellij.mcpserver.McpToolsProvider;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.liuzhihang.doc.view.config.YApiSettings;
import com.liuzhihang.doc.view.exception.McpException;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class YApiToolsetIntegrationTest extends BasePlatformTestCase {
    public void testIdeaDiscoversAllThreeToolsAndBuildsInputSchemas() {
        var tools = McpToolsProvider.Companion.getEP().getExtensionList().stream()
                .flatMap(provider -> provider.getTools().stream()).map(McpTool::getDescriptor)
                .filter(tool -> tool.getName().endsWith("yapi_api_doc") || tool.getName().equals("find_yapi_api_docs"))
                .toList();
        assertEquals(3, tools.size());
        for (var tool : tools) {
            var properties = tool.getInputSchema().getPropertiesSchema().keySet();
            switch (tool.getName()) {
                case "get_yapi_api_doc" -> assertEquals(Set.of("url"), properties);
                case "find_yapi_api_docs" -> assertEquals(Set.of("projectPath", "url", "method"), properties);
                case "upload_yapi_api_doc" -> assertEquals(Set.of("projectPath", "reference"), properties);
                default -> fail(tool.getName());
            }
        }
    }

    public void testReadsDetailAndFindsAllMatchingMethodsAcrossPages() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/site/api/interface/", exchange -> {
            String query = exchange.getRequestURI().getRawQuery();
            String body;
            if (!query.contains("token=fixture") || !"GET".equals(exchange.getRequestMethod())) {
                body = "{\"errcode\":406}";
            } else if (exchange.getRequestURI().getPath().endsWith("/list") && query.contains("project_id=42")) {
                boolean first = query.contains("page=1");
                body = """
                        {"errcode":0,"data":{"count":2,"total":2,"list":[
                          {"_id":%d,"method":"%s","path":"/orders","title":"Orders"}]}}
                        """.formatted(first ? 1 : 2, first ? "GET" : "POST");
            } else if (query.contains("id=1")) {
                body = """
                        {"errcode":0,"data":{"_id":1,"project_id":42,"method":"GET","path":"/orders",
                         "req_query":[{"name":"q"}],"res_body":"{}","desc":"Order details"}}
                        """;
            } else {
                body = "{\"errcode\":490}";
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/site";
        var settings = YApiSettings.getInstance(getProject());
        var snapshot = new YApiSettings();
        snapshot.loadState(settings);
        settings.setUrl(base + "/");
        settings.setProjectId(42L);
        settings.setToken("fixture");
        try {
            ApplicationManager.getApplication().executeOnPooledThread(() -> {
                JsonObject found = YApiDocumentLookup.find(getProject(), "https://business.example/orders?q=abc", null);
                assertTrue(found.get("found").getAsBoolean());
                assertEquals(2, found.getAsJsonArray("matches").size());
                String link = found.getAsJsonArray("matches").get(0).getAsJsonObject().get("yapiUrl").getAsString();
                JsonObject detail = YApiDocumentLookup.get(link + "?view=1#description");
                assertEquals("Order details", detail.get("desc").getAsString());
                assertEquals("q", detail.getAsJsonArray("req_query").get(0).getAsJsonObject().get("name").getAsString());
                assertEquals("{}", detail.get("res_body").getAsString());
                assertEquals(1, YApiDocumentLookup.find(getProject(), "/orders", "post").getAsJsonArray("matches").size());
                assertFalse(YApiDocumentLookup.find(getProject(), "/order", null).get("found").getAsBoolean());
                for (String wrong : new String[]{link.replace("/42/", "/43/"), link.replace("/site/", "/site2/")}) {
                    var failure = org.junit.Assert.assertThrows(McpException.class, () -> YApiDocumentLookup.get(wrong));
                    assertEquals(McpException.Code.YAPI_NOT_CONFIGURED, failure.getCode());
                }
                return null;
            }).get(20, TimeUnit.SECONDS);
        } finally {
            settings.loadState(snapshot);
            server.stop(0);
        }
    }
}
