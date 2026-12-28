package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NotesTest extends Base {
  private Reply put(String who, long id, long q, String note) throws Exception {
    return call(who, "PUT", "/attempts/" + id + "/questions/" + q + "/note", "{\"note\": \"" + note + "\"}");
  }

  private String note(long id) throws Exception {
    var n = get("ada", "/attempts/" + id + "/review").body().get("missed").get(0).get("note");
    return n.isNull() ? null : n.asString();
  }

  @Test
  void setChangeRemove() throws Exception {
    long id = done("ada", 2);
    assertThat(note(id)).isNull();
    assertThat(put("ada", id, 103, "compare as decimals").status()).isEqualTo(204);
    assertThat(note(id)).isEqualTo("compare as decimals");
    assertThat(put("ada", id, 103, "  use 0.4 ").status()).isEqualTo(204);
    assertThat(note(id)).isEqualTo("use 0.4");
    refused(put("ada", id, 103, "x".repeat(501)), 400);
    refused(call("ada", "PUT", "/attempts/" + id + "/questions/103/note", "{}"), 400);
    assertThat(note(id)).isEqualTo("use 0.4");
    assertThat(put("ada", id, 103, "   ").status()).isEqualTo(204);
    assertThat(note(id)).isNull();
    assertThat(put("ada", id, 103, "y".repeat(500)).status()).isEqualTo(204);
  }

  @Test
  void refusals() throws Exception {
    long id = done("ada", 2);
    refused(put("ben", id, 103, "mine"), 404);
    refused(put("ada", id, 201, "other quiz"), 404);
    refused(put("ada", start("ada", 1), 103, "too early"), 409);
    assertThat(note(id)).isNull();
  }
}
