package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StatsTest extends Base {
  @Test
  void countsSubmittedAttemptsOnly() throws Exception {
    assertThat(numbers("ada")).isEqualTo("0 0 0 0");
    start("ada", 1);
    assertThat(numbers("ada")).isEqualTo("0 0 0 0");
    long id = start("ada", 1);
    submit("ada", id, "{\"answers\": [{\"questionId\": 101, \"choice\": 2}, {\"questionId\": 102, \"choice\": 1}]}");
    assertThat(numbers("ada")).isEqualTo("1 2 1 3");
    done("ada", 5);
    done("ben", 4);
    call("ada", "POST", "/attempts/" + id + "/retry", "");
    assertThat(numbers("ada")).isEqualTo("2 7 6 3");
    assertThat(numbers("ben")).isEqualTo("1 4 4 1");
    refused(get(null, "/me/stats"), 401);
  }

  private String numbers(String who) throws Exception {
    var b = get(who, "/me/stats").body();
    return b.get("attempts").asInt() + " " + b.get("answered").asInt() + " " + b.get("right").asInt()
        + " " + b.get("skipped").asInt();
  }
}
