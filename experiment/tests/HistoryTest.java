package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HistoryTest extends Base {
  @Test
  void ownAttemptsNewestFirst() throws Exception {
    done("ben", 1);
    long first = done("ada", 3);
    long retry = call("ada", "POST", "/attempts/" + first + "/retry", "").body().get("id").asLong();
    var list = get("ada", "/attempts").body();
    assertThat(list.size()).isEqualTo(2);
    assertThat(list.get(0).get("id").asLong()).isEqualTo(retry);
    assertThat(list.get(0).get("score").isNull()).isTrue();
    assertThat(list.get(0).get("submitted").asBoolean()).isFalse();
    assertThat(list.get(0).get("questions").asInt()).isEqualTo(2);
    assertThat(list.get(0).get("retryOf").asLong()).isEqualTo(first);
    assertThat(list.get(1).get("score").asInt()).isEqualTo(3);
    assertThat(list.get(1).get("questions").asInt()).isEqualTo(5);
    assertThat(list.get(1).get("title").asString()).isEqualTo("Fractions and percentages");
  }

  @Test
  void emptyAndSignedOut() throws Exception {
    db.sql("DELETE FROM attempt_question").update();
    db.sql("DELETE FROM attempt WHERE retry_of IS NOT NULL").update();
    db.sql("DELETE FROM attempt").update();
    assertThat(get("ben", "/attempts").text()).isEqualTo("[]");
    refused(get(null, "/attempts"), 401);
  }
}
