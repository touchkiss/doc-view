package com.liuzhihang.doc.view.utils;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class GrpcRestRequestBuilderTest {
    @Test public void formatsGrpcUrlForConfiguredHost() {
        assertTrue(GrpcRestRequestBuilder.build("http://localhost:9090/", "demo.UserService", "Find",
                List.of(), true, null).contains("GRPC localhost:9090/demo.UserService/Find"));
        assertTrue(GrpcRestRequestBuilder.build("https://host", "S", "M",
                List.of(), false, null).contains("GRPC grpcs://host/S/M"));
    }
}
