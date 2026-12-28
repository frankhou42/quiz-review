package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DraftTest extends Base {
  private Reply draft(String who, long id, String answers) throws Exception {
    return call(who, "PUT", "/attempts/" + id + "/draft", "{\"answers\": [" + answers + "]}");
  }

  private String chosen(long id) throws Exception {
    var out = new StringBuilder();
    for (var q : get("ada", "/attempts/" + id).body().get("questions")) {
      out.append(q.get("chosen").isNull() ? "-" : q.get("chosen").asString());
    }
    return out.toString();
  }

  private static final String ONE = "{\"questionId\": 101, \"choice\": 3}";
  private static final String TWO = "{\"questionId\": 102, \"choice\": 2}";

  @Test
  void savesAndReplaces() throws Exception {
    long id = start("ada", 1);
    assertThat(chosen(id)).isEqualTo("-----");
    assertThat(draft("ada", id, ONE + "," + TWO).status()).isEqualTo(204);
    assertThat(chosen(id)).isEqualTo("32---");
    assertThat(get("ada", "/attempts/" + id).body().get("submitted").asBoolean()).isFalse();
    assertThat(draft("ada", id, TWO).status()).isEqualTo(204);
    assertThat(chosen(id)).isEqualTo("-2---");
    refused(draft("ada", id, ONE + "," + "{\"questionId\": 201, \"choice\": 1}"), 400);
    refused(draft("ada", id, "{\"questionId\": 101, \"choice\": 9}"), 400);
    refused(draft("ada", id, ONE + "," + ONE), 400);
    assertThat(chosen(id)).isEqualTo("-2---");
    refused(draft("ben", id, ONE), 404);
  }

  @Test
  void submittingIgnoresTheDraft() throws Exception {
    long id = start("ada", 1);
    draft("ada", id, TWO);
    assertThat(submit("ada", id, "{\"answers\": []}").body().get("score").asInt()).isZero();
    assertThat(get("ada", "/attempts/" + id + "/review").body().get("missed").size()).isEqualTo(5);
    refused(draft("ada", id, TWO), 409);
  }
}
