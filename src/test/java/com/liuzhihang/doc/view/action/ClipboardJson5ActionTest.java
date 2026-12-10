package com.liuzhihang.doc.view.action;

import com.intellij.notification.Notification;
import com.intellij.notification.Notifications;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiFile;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

public final class ClipboardJson5ActionTest extends LightJavaCodeInsightFixtureTestCase {
    private static final String ACTION_ID = "liuzhihang.doc.sourceComments.clipboardJson5";

    @Override
    protected LightProjectDescriptor getProjectDescriptor() {
        return JAVA_21;
    }

    public void testProjectMenuAnnotatesClipboardUsingSelectedJavaFile() {
        myFixture.addClass("""
                package com.fasterxml.jackson.annotation;
                public @interface JsonProperty { String value(); }
                """);
        var file = myFixture.addFileToProject("OrderListReq.java", """
                import com.fasterxml.jackson.annotation.JsonProperty;
                class OrderListReq {
                    /** 分页参数 */
                    Pagination pagination;
                    /** 订单 Tab 筛选值 */
                    String tab;
                    /** 不应补充这个字段 */
                    String reviewStatus;
                    static class Pagination {
                        /** 每页条数 */
                        @JsonProperty("page_size") int pageSize;
                        /** 下一页游标 */
                        @JsonProperty("next_cursor") String cursor;
                    }
                }
                """);
        myFixture.configureByText("Other.java", "class Other { int <caret>unrelated; }");
        String input = """
                {"pagination":{"page_size":10,"next_cursor":""},"tab":"ALL","unknown":[null,9223372036854775809]}
                """;
        String output = convert(file, input, NotificationType.INFORMATION);
        assertTrue(output, output.contains("// 分页参数\n  \"pagination\""));
        assertTrue(output, output.contains("// 每页条数\n    \"page_size\": 10"));
        assertTrue(output, output.contains("// 下一页游标\n    \"next_cursor\": \"\""));
        assertTrue(output, output.contains("// 订单 Tab 筛选值\n  \"tab\": \"ALL\""));
        assertTrue(output, output.contains("\"unknown\": [\n    null,\n    9223372036854775809"));
        assertFalse(output, output.contains("reviewStatus") || output.contains("review_status"));
    }

    public void testProjectMenuMatchesProtoMessageAndAnnotatesRepeatedObjects() {
        var file = myFixture.addFileToProject("types.proto", """
                syntax = "proto3";
                message Unrelated { string other = 1; }
                message Request {
                    // 出货列表
                    repeated Item order_items = 1;
                    message Item {
                        // 商品编号
                        int64 item_id = 1;
                    }
                }
                """);
        myFixture.configureByText("Other.java", "class Other {}");
        String output = convert(file, """
                {"orderItems":[{"itemId":"100"},{"item_id":"200"}]}
                """, NotificationType.INFORMATION);
        assertTrue(output, output.contains("// 出货列表\n  \"orderItems\""));
        assertTrue(output, output.contains("// 商品编号\n      \"itemId\": \"100\""));
        assertTrue(output, output.contains("// 商品编号\n      \"item_id\": \"200\""));
    }

    public void testInvalidJsonLeavesClipboardUntouched() {
        var file = myFixture.configureByText("Request.java", "class Request { int id; }");
        String input = "{id: 1}";
        assertEquals(input, convert(file, input, NotificationType.ERROR));
    }

    public void testDuplicateNamesLeaveClipboardUntouched() {
        var file = myFixture.configureByText("Request.java", "class Request { int id; }");
        String input = "{\"id\": 1, \"id\": 2}";
        assertEquals(input, convert(file, input, NotificationType.ERROR));
    }

    public void testAmbiguousProtoMessageLeavesClipboardUntouched() {
        var file = myFixture.addFileToProject("types.proto", """
                syntax = "proto3";
                message First { string id = 1; }
                message Second { string id = 1; }
                """);
        myFixture.configureByText("Other.java", "class Other {}");
        String input = "{\"id\": \"123\"}";
        assertEquals(input, convert(file, input, NotificationType.WARNING));
    }

    private String convert(PsiFile file, String input, NotificationType expectedStatus) {
        var manager = ActionManager.getInstance();
        var action = manager.getAction(ACTION_ID);
        assertNotNull("The JSON5 action must be registered", action);
        var group = (ActionGroup) manager.getAction("liuzhihang.doc.sourceComments");
        assertTrue(Arrays.asList(group.getChildren(null)).contains(action));

        var clipboard = CopyPasteManager.getInstance();
        var original = clipboard.getContents();
        var status = new AtomicReference<Notification>();
        Notifications listener = new Notifications() {
            @Override
            public void notify(Notification notification) {
                if ("doc-view.NotificationGroup".equals(notification.getGroupId())) {
                    status.set(notification);
                }
            }
        };
        ApplicationManager.getApplication().getMessageBus().connect(getTestRootDisposable())
                .subscribe(Notifications.TOPIC, listener);
        getProject().getMessageBus().connect(getTestRootDisposable()).subscribe(Notifications.TOPIC, listener);
        try {
            clipboard.setContents(new StringSelection(input));
            var context = SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, getProject())
                    .add(CommonDataKeys.VIRTUAL_FILE_ARRAY, new VirtualFile[]{file.getVirtualFile()})
                    .add(CommonDataKeys.PSI_FILE, myFixture.getFile())
                    .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                    .build();
            var event = AnActionEvent.createFromAnAction(action, null, ActionPlaces.PROJECT_VIEW_POPUP, context);
            action.update(event);
            assertTrue(event.getPresentation().isEnabledAndVisible());
            action.actionPerformed(event);
            PlatformTestUtil.waitWithEventsDispatching("Clipboard JSON5 action completed", () -> status.get() != null, 10);
            assertEquals(status.get().getContent(), expectedStatus, status.get().getType());
            return clipboard.getContents(DataFlavor.stringFlavor);
        } finally {
            clipboard.setContents(original == null ? new StringSelection("") : original);
            if (status.get() != null) status.get().expire();
        }
    }
}
