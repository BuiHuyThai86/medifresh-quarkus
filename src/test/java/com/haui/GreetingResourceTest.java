package com.haui;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@QuarkusTest
class GreetingResourceTest {

    @Test
    void testLoginPageEndpoint() {
        given()
          .when().get("/login")
          .then()
             .statusCode(200);
    }

    @Test
    void testHomepageRendersRedesignedHeaderAndHero() {
        given()
          .when().get("/")
          .then()
             .statusCode(200)
             .body(containsString("MediFresh"))
             .body(containsString("OTC · VITAMIN · TƯ VẤN"))
             .body(containsString("Sản phẩm"))
             .body(containsString("Tư vấn AI"))
             .body(containsString("Tra cứu đơn"))
             .body(not(containsString("/#cam-ket")))
             .body(containsString("Đúng thuốc,"))
             .body(containsString("đúng người, đúng"))
             .body(containsString("Hỏi trợ lý AI"))
             .body(containsString("Xem sản phẩm"))
             .body(containsString("Dược sĩ đã kiểm duyệt"))
             .body(containsString("id=\"cart-count\""))
             .body(containsString("/client/img/hero-pharmacy.jpg"));

        given()
          .when().get("/client/img/hero-pharmacy.jpg")
          .then()
             .statusCode(200);
    }

    @Test
    void testCategoryPageStillRenders() {
        given()
          .when().get("/category")
          .then()
             .statusCode(200)
             .body(containsString("MediFresh"))
             .body(containsString("id=\"searchInput\""))
             .body(containsString("id=\"headerSearchToggle\""))
             .body(containsString("mf-header-search-row open"));
    }
}
