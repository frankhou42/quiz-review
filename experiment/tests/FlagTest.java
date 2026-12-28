package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

/** Every test gets its own database. In the first run they shared one, and saw each other's flags. */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class FlagTest extends Base {
  private Reply flag(String who, long q, String reason) throws Exception {
    return call(who, "POST", "/questions/" + q + "/flag", "{\"reason\": \"" + reason + "\"}");
  }

  @Test
  void flagAndChange() throws Exception {
    done("ada", 1);
    assertThat(flag("ada", 103, "TYPO").status()).isEqualTo(201);
    assertThat(flag("ada", 101, "UNCLEAR").status()).isEqualTo(201);
    assertThat(flag("ada", 103, "WRONG_ANSWER").status()).isEqualTo(201);
    refused(flag("ada", 103, "BORING"), 400);
    refused(flag("ada", 103, ""), 400);
    refused(call("ada", "POST", "/questions/103/flag", "{}"), 400);
    var list = get("ada", "/flags").body();
    assertThat(list.size()).isEqualTo(2);
    assertThat(list.get(0).get("questionId").asLong()).isEqualTo(101);
    assertThat(list.get(1).get("reason").asString()).isEqualTo("WRONG_ANSWER");
    assertThat(get("ben", "/flags").text()).isEqualTo("[]");
  }

  @Test
  void onlyQuestionsOfSubmittedAttempts() throws Exception {
    start("ben", 1);
    refused(flag("ben", 101, "TYPO"), 404);
    refused(flag("ben", 9999, "TYPO"), 404);
    done("ben", 0);
    assertThat(flag("ben", 101, "TYPO").status()).isEqualTo(201);
  }

  @Test
  void twoAtTheSameMoment() throws Exception {
    done("ada", 1);
    for (long q = 101; q <= 105; q++) {
      long id = q;
      var gate = new java.util.concurrent.CountDownLatch(1);
      try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
        var all = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
        for (int i = 0; i < 4; i++) {
          all.add(pool.submit(() -> {
            gate.await();
            return flag("ada", id, "TYPO").status();
          }));
        }
        gate.countDown();
        for (var f : all) {
          assertThat(f.get()).isEqualTo(201);
        }
      }
    }
    assertThat(get("ada", "/flags").body().size()).isEqualTo(5);
  }
}
