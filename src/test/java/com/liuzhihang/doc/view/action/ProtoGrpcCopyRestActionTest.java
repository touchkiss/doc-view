package com.liuzhihang.doc.view.action;

import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;

public final class ProtoGrpcCopyRestActionTest extends LightJavaCodeInsightFixtureTestCase {
    private static final String PROTO = """
            syntax = "proto3";
            package demo;

            service UserService {
              // 查询用户
              // 使用用户编号查询
              rpc <caret>Find(FindRequest) returns (FindResponse);
            }

            message FindRequest {
              // 用户编号
              string user_id = 1;
              bool active = 2; // 是否启用
              int32 limit = 3;
            }

            message FindResponse {}
            """;

    public void testJson5CopiesRpcComment() {
        String request = copy("json5");
        assertTrue(request, request.contains("# 查询用户\n# 使用用户编号查询\nGRPC "));
        assertTrue(request, request.contains("/demo.UserService/Find\n"));
    }

    public void testJson5CopiesFieldCommentsInsideBody() {
        String request = copy("json5");
        assertEquals("""
                {
                  // 用户编号
                  "user_id": "",
                  // 是否启用
                  "active": false,
                  "limit": 0
                }
                """, request.substring(request.indexOf("\n\n") + 2));
    }

    public void testJson5CopiesBlockCommentsOnFields() {
        String proto = PROTO.replace("// 用户编号", """
                /** 用户编号
                   * 唯一标识
                   */""").replace("bool active = 2; // 是否启用", "bool active = 2; /* 是否启用 */");
        String request = copy("json5", proto);
        assertTrue(request, request.contains("  // 用户编号\n  // 唯一标识\n  \"user_id\": \"\""));
        assertTrue(request, request.contains("  // 是否启用\n  \"active\": false"));
    }

    public void testJson5CopiesFieldsFromImportedRpcRequest() {
        myFixture.addFileToProject("request.proto", """
                syntax = "proto3";
                package types;
                message FindRequest {
                  // 正确的用户编号
                  string user_id = 1;
                }
                """);
        String proto = """
                syntax = "proto3";
                package demo;
                import "request.proto";
                service UserService {
                  // 查询用户
                  rpc <caret>Find(.types.FindRequest) returns (FindResponse);
                }
                message FindRequest { string unrelated = 1; }
                message FindResponse {}
                """;
        String request = copy("json5", proto);
        assertTrue(request, request.contains("# 查询用户\nGRPC "));
        assertTrue(request, request.contains("  // 正确的用户编号\n  \"user_id\": \"\""));
        assertFalse(request, request.contains("unrelated"));
    }

    public void testJson5CopiesNestedAndRepeatedFieldComments() {
        String proto = """
                syntax = "proto3";
                package demo;
                service UserService {
                  rpc <caret>Find(FindRequest) returns (FindResponse);
                }
                message FindRequest {
                  message Filter {
                    // 地区
                    string region = 1;
                    // 上级筛选
                    Filter parent = 2;
                  }
                  // 筛选条件
                  Filter filter = 1;
                  // 批量筛选
                  repeated Filter filters = 2;
                }
                message FindResponse {}
                """;
        String request = copy("json5", proto);
        assertEquals("""
                {
                  // 筛选条件
                  "filter": {
                    // 地区
                    "region": "",
                    // 上级筛选
                    "parent": {}
                  },
                  // 批量筛选
                  "filters": [{
                    // 地区
                    "region": "",
                    // 上级筛选
                    "parent": {}
                  }]
                }
                """, request.substring(request.indexOf("\n\n") + 2));
    }

    public void testJson5CopiesMapValueAndOneofFieldComments() {
        String proto = """
                syntax = "proto3";
                package demo;
                service UserService {
                  rpc <caret>Find(FindRequest) returns (FindResponse);
                }
                message FindRequest {
                  // 用户分组
                  map<string, User> groups = 1;
                  oneof lookup {
                    // 按名称查询
                    string name = 2;
                    // 按编号查询
                    int32 number = 3;
                  }
                }
                message User {
                  // 用户昵称
                  string nickname = 1;
                }
                message FindResponse {}
                """;
        String request = copy("json5", proto);
        assertTrue(request, request.contains("  // 用户分组\n  \"groups\": {\n    \"key\": {\n      // 用户昵称\n      \"nickname\": \"\""));
        assertTrue(request, request.contains("  // 按名称查询\n  \"name\": \"\",\n  // 按编号查询\n  \"number\": null"));
    }

    public void testJson5CopiesRpcBlockComment() {
        String proto = PROTO.replace("// 查询用户\n  // 使用用户编号查询",
                "/** 查询用户\n   * 使用用户编号查询\n   */");
        String request = copy("json5", proto);
        assertTrue(request, request.contains("# 查询用户\n# 使用用户编号查询\nGRPC "));
    }

    public void testJson5CopiesRpcTrailingCommentInsteadOfDetachedComment() {
        String proto = PROTO.replace("// 使用用户编号查询\n", "\n")
                .replace("returns (FindResponse);", "returns (FindResponse); // 查询单个用户");
        String request = copy("json5", proto);
        assertTrue(request, request.contains("# 查询单个用户\nGRPC "));
        assertFalse(request, request.contains("# 查询用户\n"));
    }

    public void testPlainRestStillCopiesStrictJson() {
        String request = copy("json");
        assertFalse(request, request.contains("查询用户") || request.contains("用户编号") || request.contains("是否启用"));
        assertTrue(request, request.contains("\n\n{\n  \"user_id\": \"\",\n  \"active\": false,\n  \"limit\": 0\n}\n"));
    }

    private String copy(String format) {
        return copy(format, PROTO);
    }

    private String copy(String format, String proto) {
        myFixture.configureByText("Users.proto", proto);
        CopyPasteManager clipboard = CopyPasteManager.getInstance();
        var previous = clipboard.getContents();
        try {
            clipboard.setContents(new StringSelection(""));
            myFixture.testAction(ActionManager.getInstance().getAction("liuzhihang.doc.grpc.copy.rest." + format));
            String request = clipboard.getContents(DataFlavor.stringFlavor);
            assertNotNull(request);
            assertTrue(request, request.startsWith("### demo.UserService/Find\n"));
            return request;
        } finally {
            clipboard.setContents(previous == null ? new StringSelection("") : previous);
        }
    }
}
