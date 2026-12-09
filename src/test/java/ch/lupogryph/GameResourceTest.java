package ch.lupogryph;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;

@QuarkusTest
class GameResourceTest {

    @Test
    void buyAndSell() {
        given().post("/api/reset").then().statusCode(200).body("cash", is(10000.0f)).body("stocks", hasSize(10))
                .body("stocks[0].history", hasSize(1));
        given().post("/api/buy/STB/1").then().statusCode(200).body("total", is(10000.0f));
        given().post("/api/sell/STB/2").then().statusCode(400);
        given().post("/api/buy/STB/1000000").then().statusCode(400);
        given().post("/api/sell/STB/1").then().statusCode(200).body("cash", is(10000.0f));
    }

    @Test
    void pageIsServed() {
        given().when().get("/index.xhtml").then().statusCode(200);
    }
}
