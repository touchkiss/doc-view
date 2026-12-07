package com.liuzhihang.doc.view.integration.intellij.mcp;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.util.xmlb.XmlSerializer;
import com.intellij.util.ui.UIUtil;
import com.liuzhihang.doc.view.ui.settings.YApiSettingForm;
import javax.swing.JComboBox;
import com.liuzhihang.doc.view.config.YApiProfiles;
import com.liuzhihang.doc.view.config.YApiSettings;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

public class YApiSharedProfilesTest extends BasePlatformTestCase {
    public void testProjectSettingsOnlyPersistSelectedProfileIdAndResetDiscardsDraft() throws Exception {
        var registry = YApiProfiles.getInstance();
        var original = registry.getState();
        var local = YApiSettings.getInstance(getProject());
        var previous = local.snapshot();
        var entry = new YApiProfiles.Entry("shared", "Orders", "https://yapi.example", 3, "shared-secret");
        try {
            assertTrue(registry.replace(registry.snapshot(), List.of(entry)));
            local.setProfileId(null);
            local.setToken("legacy-secret");
            var form = new YApiSettingForm(getProject());
            try {
                var selector = UIUtil.findComponentOfType(form.getRootPanel(), JComboBox.class);
                assertNotNull(selector);
                selector.setSelectedItem(entry);
                assertTrue(form.isModified());
                form.reset();
                assertNull(local.getProfileId());
                assertEquals("legacy-secret", local.getToken());
                selector.setSelectedItem(entry);
                form.apply();
                assertEquals("shared", local.getProfileId());
                assertEquals("", local.getToken());
                assertEquals("shared-secret", YApiProfiles.effective(getProject()).getToken());
                assertFalse(form.isModified());
            } finally {
                form.dispose();
            }
        } finally {
            local.loadState(previous);
            registry.loadState(original);
        }
    }

    public void testSelectedProjectFirstThenOtherTokensIncludingClosedProjects() throws Exception {
        List<String> calls = new CopyOnWriteArrayList<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/interface/", exchange -> respond(exchange, calls));
        server.start();
        var registry = YApiProfiles.getInstance();
        var original = registry.getState();
        var settings = YApiSettings.getInstance(getProject());
        var originalSettings = settings.snapshot();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        var first = new YApiProfiles.Entry("one", "Current", base, 1, "one-fixture");
        var second = new YApiProfiles.Entry("two", "Other", base, 2, "two-fixture");
        try {
            assertTrue(registry.replace(registry.snapshot(), List.of(second, first)));
            settings.setProfileId("one");
            var persisted = XmlSerializer.deserialize(XmlSerializer.serialize(registry.getState()), YApiProfiles.Stored.class);
            registry.loadState(persisted);
            assertEquals("one-fixture", YApiProfiles.effective(getProject()).getToken());
            assertFalse(first.toString().contains(first.getToken()));
            ApplicationManager.getApplication().executeOnPooledThread(() -> {
                assertTrue(YApiDocumentLookup.find(getProject(), "/local", null).get("found").getAsBoolean());
                assertEquals(List.of("list1"), calls);
                calls.clear();
                var found = YApiDocumentLookup.find(getProject(), "/other", "get");
                assertEquals(List.of("list1", "list2"), calls);
                assertTrue(found.get("complete").getAsBoolean());
                String detail = found.getAsJsonArray("matches").get(0).getAsJsonObject().get("yapiUrl").getAsString();
                calls.clear();
                assertEquals("/other", YApiDocumentLookup.get(detail).get("path").getAsString());
                assertEquals(List.of("get2"), calls);
                calls.clear();
                settings.setProfileId("two");
                assertTrue(YApiDocumentLookup.find(getProject(), "/other", null).get("found").getAsBoolean());
                assertEquals(List.of("list2"), calls);
                return null;
            }).get(20, TimeUnit.SECONDS);
            var broken = new YApiProfiles.Entry("two", "Other", base, 2, "outdated-fixture");
            assertTrue(registry.replace(registry.snapshot(), List.of(first, broken)));
            assertEquals("outdated-fixture", YApiProfiles.effective(getProject()).getToken());
            var incomplete = ApplicationManager.getApplication().executeOnPooledThread(() ->
                    YApiDocumentLookup.find(getProject(), "/unknown", null)).get(20, TimeUnit.SECONDS);
            assertFalse(incomplete.get("complete").getAsBoolean());
            assertFalse(incomplete.has("found"));
            assertEquals("YAPI_SEARCH_INCOMPLETE", incomplete.get("errorCode").getAsString());
            assertFalse(incomplete.toString().contains("outdated-fixture"));
        } finally {
            settings.loadState(originalSettings);
            registry.loadState(original);
            server.stop(0);
        }
    }

    private static void respond(HttpExchange exchange, List<String> calls) throws IOException {
        var uri = exchange.getRequestURI();
        boolean first = uri.getRawQuery().contains("token=one-fixture");
        int projectId = first ? 1 : 2;
        boolean get = uri.getPath().endsWith("/get");
        calls.add((get ? "get" : "list") + projectId);
        String path = first ? "/local" : "/other";
        String row = """
                {"_id":%d,"project_id":%d,"path":"%s","method":"GET"}
                """.formatted(projectId, projectId, path);
        String data = get ? row : "{\"count\":1,\"list\":[" + row + "]}";
        String body = "{\"errcode\":0,\"data\":" + data + "}";
        if ((!first && !uri.getRawQuery().contains("token=two-fixture"))
                || !uri.getRawQuery().contains((get ? "id=" : "project_id=") + projectId)) {
            body = "{\"errcode\":406}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
