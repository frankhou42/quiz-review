package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BestTest extends Base {
  @Test
  void bestFullAttempt() throws Exception {
    done("ben", 5);
    refused(get("ada", "/quizzes/1/best"), 404);
    long open = start("ada", 1);
    refused(get("ada", "/quizzes/1/best"), 404);
    done("ada", 2);
    long best = done("ada", 4);
    done("ada", 4);
    long retry = call("ada", "POST", "/attempts/" + best + "/retry", "").body().get("id").asLong();
    submit("ada", retry, "{\"answers\": [{\"questionId\": 105, \"choice\": 2}]}");
    var r = get("ada", "/quizzes/1/best");
    assertThat(r.status()).isEqualTo(200);
    assertThat(r.body().get("attemptId").asLong()).isEqualTo(best).isNotEqualTo(open);
    assertThat(r.body().get("score").asInt()).isEqualTo(4);
    assertThat(r.body().get("questions").asInt()).isEqualTo(5);
    refused(get("ada", "/quizzes/99/best"), 404);
  }

  @Test
  void aPerfectRetryDoesntBeatAFullAttempt() throws Exception {
    long first = done("ben", 1);
    long retry = call("ben", "POST", "/attempts/" + first + "/retry", "").body().get("id").asLong();
    var all = "{\"answers\": [{\"questionId\": 102, \"choice\": 2}, {\"questionId\": 103, \"choice\": 2},"
        + "{\"questionId\": 104, \"choice\": 2}, {\"questionId\": 105, \"choice\": 2}]}";
    submit("ben", retry, all);
    long bestOfAll = get("ben", "/quizzes/1/best").body().get("attemptId").asLong();
    assertThat(bestOfAll).isNotEqualTo(retry);
  }
}
