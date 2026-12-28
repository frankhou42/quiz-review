package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SingleTest extends Base {
  private Reply check(String who, long id, long q, String choice) throws Exception {
    return call(who, "POST", "/attempts/" + id + "/questions/" + q + "/check", "{\"choice\": " + choice + "}");
  }

  @Test
  void rightAndWrong() throws Exception {
    long id = done("ada", 2);
    String before = get("ada", "/attempts/" + id + "/review").text();
    assertThat(check("ada", id, 103, "2").text()).isEqualTo("{\"right\":true}");
    assertThat(check("ada", id, 103, "1").text()).isEqualTo("{\"right\":false}");
    assertThat(get("ada", "/attempts/" + id + "/review").text()).isEqualTo(before);
  }

  @Test
  void refusals() throws Exception {
    long id = done("ada", 2);
    refused(check("ada", id, 101, "2"), 404);
    refused(check("ada", id, 201, "1"), 404);
    refused(check("ben", id, 103, "2"), 404);
    refused(check("ada", id, 103, "7"), 400);
    refused(check("ada", id, 103, "null"), 400);
    refused(check("ada", start("ada", 1), 103, "2"), 409);
  }
}
