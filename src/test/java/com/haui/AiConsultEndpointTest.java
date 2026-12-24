package com.haui;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class AiConsultEndpointTest {

    @Test
    void testAiConsultEmptyMessageReturns400() {
        given()
                .contentType(ContentType.JSON)
                .body("{\"message\":\"\",\"sessionId\":\"\"}")
                .when()
                .post("/api/ai/consult")
                .then()
                .statusCode(400)
                .body("success", is(false))
                .body("reply", not(emptyOrNullString()));
    }

    @Test
    void testAiConsultQueriesMysqlAndReturnsAdvice() {
        given()
                .contentType(ContentType.JSON)
                .body("{\"message\":\"Thuốc hạ sốt, giảm đau cho người lớn\",\"sessionId\":\"it-rag-1\"}")
                .when()
                .post("/api/ai/consult")
                .then()
                .statusCode(200)
                .body("success", is(true))
                .body("sessionId", equalTo("it-rag-1"))
                .body("reply", not(emptyOrNullString()))
                .body("products", notNullValue());
    }
}
