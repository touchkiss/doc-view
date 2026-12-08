package com.liuzhihang.doc.view.utils;

import com.google.gson.*;
import com.liuzhihang.doc.view.dto.*;
import com.liuzhihang.doc.view.enums.ContentTypeEnum;
import com.liuzhihang.doc.view.render.MarkdownExamples;
import com.liuzhihang.doc.view.config.YApiSettings;
import com.liuzhihang.doc.view.integration.dto.YApiCat;
import com.liuzhihang.doc.view.service.impl.YapiSaveFactory;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class PostmanCollectionBuilderTest {
    @Test public void createsImportableCollectionWithCommentedJsonAndRequestMetadata() {
        CodeDocument doc = new CodeDocument("创建用户"); doc.setMethod("post"); doc.setPath("/users/{id}"); doc.setContentType(ContentTypeEnum.JSON);
        RequestParameter id = new RequestParameter(); id.setName("id"); id.setExample("42");
        RequestParameter query = new RequestParameter(); query.setName("search"); query.setExample("a & b"); query.setDesc("搜索条件"); doc.setReqParamList(List.of(id, query));
        RequestHeader header = new RequestHeader(); header.setName("Authorization"); header.setValue("Bearer token"); header.setDesc("令牌"); doc.setHeaderList(List.of(header));
        doc.setReqBodyExample("{\"name\":\"Alice\"}"); SchemaNode field = new SchemaNode(); field.setName("name"); field.setDesc("姓名"); doc.getReqBody().setChildList(List.of(field));
        JsonObject collection = JsonParser.parseString(PostmanCollectionBuilder.build(doc)).getAsJsonObject();
        assertEquals("https://schema.getpostman.com/json/collection/v2.1.0/collection.json", collection.getAsJsonObject("info").get("schema").getAsString());
        JsonObject request = collection.getAsJsonArray("item").get(0).getAsJsonObject().getAsJsonObject("request");
        assertEquals("POST", request.get("method").getAsString());
        assertTrue(request.getAsJsonObject("url").get("raw").getAsString().contains("/users/42"));
        assertEquals("a & b", request.getAsJsonObject("url").getAsJsonArray("query").get(0).getAsJsonObject().get("value").getAsString());
        assertEquals("令牌", request.getAsJsonArray("header").get(0).getAsJsonObject().get("description").getAsString());
        assertTrue(request.getAsJsonObject("body").get("raw").getAsString().contains("// 姓名"));
        assertEquals("json", request.getAsJsonObject("body").getAsJsonObject("options").getAsJsonObject("raw").get("language").getAsString());
    }
    @Test public void formAndGetAreRepresentedAsStructuredParameters() {
        CodeDocument doc = new CodeDocument("查询"); doc.setPath("/search"); doc.setMethod("POST"); doc.setContentType(ContentTypeEnum.FORM);
        RequestParameter p = new RequestParameter(); p.setName("q"); p.setExample("hello & goodbye"); doc.setReqParamList(List.of(p));
        JsonObject req = JsonParser.parseString(PostmanCollectionBuilder.build(doc)).getAsJsonObject().getAsJsonArray("item").get(0).getAsJsonObject().getAsJsonObject("request");
        assertEquals("hello & goodbye", req.getAsJsonObject("body").getAsJsonArray("urlencoded").get(0).getAsJsonObject().get("value").getAsString());
        doc.setMethod("GET"); req = JsonParser.parseString(PostmanCollectionBuilder.build(doc)).getAsJsonObject().getAsJsonArray("item").get(0).getAsJsonObject().getAsJsonObject("request");
        assertFalse(req.has("body")); assertEquals("q", req.getAsJsonObject("url").getAsJsonArray("query").get(0).getAsJsonObject().get("key").getAsString());
    }

    @Test
    public void exportsMultipartFilesAndJsonPartsAlongsideQueryAndCookie() {
        CodeDocument doc = new CodeDocument("Upload");
        doc.setMethod("POST");
        doc.setPath("/upload");
        doc.setContentType(ContentTypeEnum.MULTIPART);
        RequestParameter query = new RequestParameter();
        query.setName("q");
        query.setExample("a & b");
        query.setRequired(false);
        doc.setReqParamList(List.of(query));
        RequestHeader contentType = new RequestHeader();
        contentType.setName("Content-Type");
        contentType.setValue("multipart/form-data");
        contentType.setRequired(true);
        RequestHeader cookie = new RequestHeader();
        cookie.setName("Cookie");
        cookie.setValue("session_id=abc");
        cookie.setRequired(true);
        doc.setHeaderList(List.of(contentType, cookie));
        SchemaNode file = new SchemaNode();
        file.setName("file");
        file.setExample("./example.bin");
        file.setRequired(true);
        SchemaNode meta = new SchemaNode();
        meta.setName("meta");
        meta.setExample("{\"title\":\"a;b\"}");
        meta.setRequired(false);
        doc.setMultipartParts(List.of(new MultipartPart(file, "application/octet-stream", true),
                new MultipartPart(meta, "application/json", false)));

        JsonObject request = JsonParser.parseString(PostmanCollectionBuilder.build(doc)).getAsJsonObject()
                .getAsJsonArray("item").get(0).getAsJsonObject().getAsJsonObject("request");
        var body = request.getAsJsonObject("body");
        assertEquals("formdata", body.get("mode").getAsString());
        assertEquals("./example.bin", body.getAsJsonArray("formdata").get(0).getAsJsonObject().get("src").getAsString());
        assertEquals("application/json", body.getAsJsonArray("formdata").get(1).getAsJsonObject().get("contentType").getAsString());
        assertEquals("Cookie", request.getAsJsonArray("header").get(0).getAsJsonObject().get("key").getAsString());
        assertEquals("{{host}}/upload?q=a%20%26%20b", request.getAsJsonObject("url").get("raw").getAsString());

        String curl = CurlUtils.build(doc);
        assertTrue(curl.contains("-H 'Cookie: session_id=abc'"));
        assertTrue(curl.contains("-F 'file=@./example.bin;type=application/octet-stream'"));
        assertTrue(curl.contains("-F 'meta={\"title\":\"a\\u003bb\"};type=application/json'"));
        assertFalse(curl.contains("Content-Type: multipart/form-data"));

        String http = RestRequestBuilder.build(doc, false);
        assertTrue(http.contains("POST {{host}}/upload?q=a%20%26%20b"));
        assertTrue(http.contains("Content-Type: multipart/form-data; boundary=DocViewBoundary"));
        assertTrue(http.contains("name=\"file\"; filename=\"example.bin\""));
        assertTrue(http.contains("\n< ./example.bin\n"));
        assertTrue(http.contains("name=\"meta\"\nContent-Type: application/json\n\n{\"title\":\"a;b\"}"));
        assertTrue(MarkdownExamples.requestExample(doc).contains(http.stripTrailing()));

        var yapi = new YapiSaveFactory().create(new YApiSettings(), new YApiCat(), doc);
        assertEquals("form", yapi.getReqBodyType());
        assertEquals("file", yapi.getReqBodyForm().getFirst().getType());
        assertEquals("meta", yapi.getReqBodyForm().getLast().getName());
        assertEquals("q", yapi.getReqQuery().getFirst().getName());
    }
}
