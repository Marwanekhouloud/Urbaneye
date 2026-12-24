package com.example.api_gatway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "urbaneye.cors.origin=http://localhost:4200")
class ApiGatwayApplicationTests {

    @LocalServerPort
    int port;

    @Test
    void handlesAngularPreflightBeforeRouting() throws Exception {
        var client = HttpClient.newHttpClient();
        String origin = "http://localhost:4200";
        for (String path : List.of("/api/v1/auth/login", "/api/incidents/1/status")) {
            String method = path.endsWith("/status") ? "PATCH" : "POST";
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                    .header("Origin", origin)
                    .header("Access-Control-Request-Method", method)
                    .header("Access-Control-Request-Headers", "authorization,content-type")
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.discarding());
            assertEquals(200, response.statusCode());
            assertEquals(List.of(origin), response.headers().allValues("Access-Control-Allow-Origin"));
            assertTrue(response.headers().firstValue("Access-Control-Allow-Methods").orElseThrow().contains(method));
        }
    }

}
