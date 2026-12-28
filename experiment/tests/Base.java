package quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.util.ArrayList;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** What the hidden tests of all tasks share. Choice 2 is right in every question of quiz 1. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:${random.uuid};DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
abstract class Base {
  @Autowired MockMvc web;
  @Autowired JdbcClient db;
  @Autowired ObjectMapper json;

  record Reply(int status, String text, JsonNode body) {}

  Reply call(String who, String method, String path, String body) throws Exception {
    var q = MockMvcRequestBuilders.request(HttpMethod.valueOf(method), "/api" + path).with(csrf());
    if (who != null) {
      q = q.with(user(who));
    }
    if (body != null) {
      q = q.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    var r = web.perform(q).andReturn().getResponse();
    String text = r.getContentAsString();
    return new Reply(r.getStatus(), text, text.isBlank() ? null : json.readTree(text));
  }

  Reply get(String who, String path) throws Exception {
    return call(who, "GET", path, null);
  }

  long start(String who, long quiz) throws Exception {
    return call(who, "POST", "/quizzes/" + quiz + "/attempts", "").body().get("id").asLong();
  }

  /** Answers the first `right` questions of quiz 1 correctly and skips the others. */
  long done(String who, int right) throws Exception {
    long id = start(who, 1);
    var all = new ArrayList<String>();
    for (int i = 1; i <= right; i++) {
      all.add("{\"questionId\": " + (100 + i) + ", \"choice\": 2}");
    }
    submit(who, id, "{\"answers\": [" + String.join(",", all) + "]}");
    return id;
  }

  Reply submit(String who, long id, String answers) throws Exception {
    var r = call(who, "POST", "/attempts/" + id + "/submit", answers);
    assertThat(r.status()).isEqualTo(200);
    return r;
  }

  void refused(Reply r, int status) {
    assertThat(r.status()).as(r.text()).isEqualTo(status);
    assertThat(r.body().get("message").asString()).isNotBlank().doesNotContain("Exception", "SQL");
  }
}
