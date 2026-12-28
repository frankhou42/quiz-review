package quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeleteTest extends Base {
  @Test
  void deletesWithAllRetries() throws Exception {
    long first = done("ada", 2);
    long second = call("ada", "POST", "/attempts/" + first + "/retry", "").body().get("id").asLong();
    submit("ada", second, "{\"answers\": []}");
    long third = call("ada", "POST", "/attempts/" + second + "/retry", "").body().get("id").asLong();
    long other = done("ada", 1);
    refused(call("ben", "DELETE", "/attempts/" + first, null), 404);
    assertThat(get("ada", "/attempts/" + first).status()).isEqualTo(200);
    assertThat(call("ada", "DELETE", "/attempts/" + first, null).status()).isEqualTo(204);
    for (long id : new long[] {first, second, third}) {
      refused(get("ada", "/attempts/" + id), 404);
    }
    assertThat(get("ada", "/attempts/" + other).status()).isEqualTo(200);
    refused(call("ada", "DELETE", "/attempts/" + first, null), 404);
    refused(call(null, "DELETE", "/attempts/" + other, null), 401);
  }

  @Test
  void aDeletedRetryCanBeAskedForAgain() throws Exception {
    long first = done("ada", 2);
    long retry = call("ada", "POST", "/attempts/" + first + "/retry", "").body().get("id").asLong();
    assertThat(call("ada", "DELETE", "/attempts/" + retry, null).status()).isEqualTo(204);
    assertThat(call("ada", "POST", "/attempts/" + first + "/retry", "").status()).isEqualTo(200);
  }
}
