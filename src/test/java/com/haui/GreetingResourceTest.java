package com.haui;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;

@QuarkusTest
class GreetingResourceTest {

    @Test
    void testLoginPageEndpoint() {
        given()
          .when().get("/login")
          .then()
             .statusCode(200);
    }
}
