package quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Every test names the criterion in ACCEPTANCE.md that it checks. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class ApiTest {
  // Quiz 1 has the questions 101 to 105, and choice 2 is right for each of them.
  private static final long QUIZ = 1;

  @Autowired MockMvc web;
  @Autowired JdbcClient db;
  @Autowired ObjectMapper json;

  private MockHttpServletResponse read(String who, String path) throws Exception {
    return web.perform(get("/api" + path).with(user(who))).andReturn().getResponse();
  }

  private MockHttpServletResponse send(String who, String path, String body) throws Exception {
    return web.perform(
            post("/api" + path)
                .with(user(who))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andReturn()
        .getResponse();
  }

  private JsonNode body(MockHttpServletResponse r) throws Exception {
    return json.readTree(r.getContentAsString());
  }

  private long start(String who) throws Exception {
    var r = send(who, "/quizzes/" + QUIZ + "/attempts", "");
    assertThat(r.getStatus()).isEqualTo(201);
    return body(r).get("id").asLong();
  }

  /** Pairs of question and choice; 0 stands for a skipped question. */
  private static String answers(long... pairs) {
    var out = new ArrayList<String>();
    for (int i = 0; i < pairs.length; i += 2) {
      String choice = pairs[i + 1] == 0 ? "null" : "" + pairs[i + 1];
      out.add("{\"questionId\": %d, \"choice\": %s}".formatted(pairs[i], choice));
    }
    return "{\"answers\": [" + String.join(",", out) + "]}";
  }

  private int submit(long id, String answers) throws Exception {
    var r = send("ada", "/attempts/" + id + "/submit", answers);
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
    return body(r).get("score").asInt();
  }

  private static List<Long> ids(JsonNode list, String field) {
    return LongStream.range(0, list.size())
        .map(i -> list.get((int) i).get(field).asLong())
        .boxed()
        .toList();
  }

  private void problem(MockHttpServletResponse r, int status) throws Exception {
    assertThat(r.getStatus()).isEqualTo(status);
    String message = body(r).get("message").asString();
    assertThat(message).endsWith(".").doesNotContain("Exception", "SELECT", "java.", "quiz.A");
    assertThat(body(r).size()).isEqualTo(1);
  }

  private long count(String table) {
    return db.sql("SELECT count(*) FROM " + table).query(Long.class).single();
  }

  // --- A. Taking a quiz

  @Test
  void a1_the_list_has_titles_and_numbers_of_questions() throws Exception {
    JsonNode list = body(read("ada", "/quizzes"));
    assertThat(list.size()).isEqualTo(3);
    assertThat(list.get(0).get("title").asString()).isEqualTo("Fractions and percentages");
    assertThat(list.get(0).get("questions").asInt()).isEqualTo(5);
  }

  @Test
  void a2_nothing_gives_the_answers_away_before_submitting() throws Exception {
    var r = send("ada", "/quizzes/" + QUIZ + "/attempts", "");
    long id = body(r).get("id").asLong();
    for (String text :
        List.of(r.getContentAsString(), read("ada", "/attempts/" + id).getContentAsString())) {
      assertThat(text).contains("What is 1/2 + 1/3?");
      assertThat(text.toLowerCase()).doesNotContain("right", "explanation", "denominator");
    }
    JsonNode q = body(r).get("questions").get(0);
    assertThat(new HashSet<>(q.propertyNames())).isEqualTo(new HashSet<>(List.of("id", "text", "choices")));
  }

  @Test
  void a4_every_question_has_one_right_choice_that_exists() {
    assertThat(
            db.sql(
                    "SELECT count(*) FROM question q JOIN choice c"
                        + " ON c.question_id = q.id AND c.place = q.right_choice")
                .query(Long.class)
                .single())
        .isEqualTo(count("question"));
  }

  @Test
  void a_quiz_that_doesnt_exist_is_404() throws Exception {
    problem(send("ada", "/quizzes/99/attempts", ""), 404);
  }

  // --- B. Scoring

  @Test
  void b1_right_wrong_and_skipped() throws Exception {
    assertThat(submit(start("ada"), answers(101, 2, 102, 2, 103, 2, 104, 2, 105, 2))).isEqualTo(5);
    assertThat(submit(start("ada"), answers(101, 1, 102, 1, 103, 1, 104, 1, 105, 1))).isZero();
    // two right, one wrong, one sent as skipped, one not sent at all
    assertThat(submit(start("ada"), answers(101, 2, 102, 2, 103, 1, 104, 0))).isEqualTo(2);
    assertThat(submit(start("ada"), answers())).isZero();
  }

  @Test
  void b2_the_browser_cant_set_the_score() throws Exception {
    long id = start("ada");
    problem(send("ada", "/attempts/" + id + "/submit", "{\"answers\": [], \"score\": 5}"), 400);
    assertThat(submit(id, answers())).isZero();
  }

  @Test
  void b3_submitting_again_returns_the_first_result() throws Exception {
    long id = start("ada");
    assertThat(submit(id, answers(101, 2))).isEqualTo(1);
    String review = read("ada", "/attempts/" + id + "/review").getContentAsString();
    assertThat(submit(id, answers(101, 2, 102, 2, 103, 2, 104, 2, 105, 2))).isEqualTo(1);
    assertThat(read("ada", "/attempts/" + id + "/review").getContentAsString()).isEqualTo(review);
  }

  @Test
  void b3_two_submissions_at_the_same_moment_give_one_result() throws Exception {
    for (int round = 0; round < 10; round++) {
      long id = start("ada");
      List<Integer> scores =
          together(
              () -> submit(id, answers(101, 2)),
              () -> submit(id, answers(101, 2, 102, 2, 103, 2)),
              () -> submit(id, answers()));
      assertThat(new HashSet<>(scores)).hasSize(1);
      JsonNode review = body(read("ada", "/attempts/" + id + "/review"));
      assertThat(review.get("score").asInt()).isEqualTo(scores.get(0));
      assertThat(review.get("missed").size()).isEqualTo(5 - scores.get(0));
    }
  }

  @Test
  void b4_answers_that_dont_fit_are_refused_and_nothing_is_saved() throws Exception {
    long id = start("ada");
    for (String bad :
        List.of(
            answers(101, 2, 201, 1), // a question of another quiz
            answers(101, 2, 9999, 1),
            answers(101, 5), // there are four choices
            answers(101, -1),
            answers(101, 2, 101, 1),
            answers(101, 0, 101, 2),
            "{\"answers\": [null]}",
            "{\"answers\": [{\"choice\": 2}]}",
            "{\"answers\": [{\"questionId\": 101, \"choice\": \"2\"}]}",
            "{\"answers\": [{\"questionId\": 101, \"choice\": 2.7}]}",
            "{\"answers\": null}",
            "{}",
            "null",
            "not json")) {
      var r = send("ada", "/attempts/" + id + "/submit", bad);
      assertThat(r.getStatus()).as(bad).isEqualTo(400);
      problem(r, 400);
    }
    assertThat(body(read("ada", "/attempts/" + id)).get("submitted").asBoolean()).isFalse();
    assertThat(
            db.sql("SELECT count(chosen) FROM attempt_question WHERE attempt_id = ?")
                .param(id)
                .query(Long.class)
                .single())
        .isZero();
    assertThat(submit(id, answers(101, 2))).isEqualTo(1);
  }

  // --- C. Review

  @Test
  void c1_c2_the_review_shows_every_missed_question_in_order() throws Exception {
    long id = start("ada");
    submit(id, answers(105, 1, 103, 2, 102, 4, 101, 2)); // 104 is skipped
    JsonNode review = body(read("ada", "/attempts/" + id + "/review"));
    JsonNode missed = review.get("missed");
    assertThat(ids(missed, "questionId")).containsExactly(102L, 104L, 105L);
    assertThat(missed.get(0).get("yours").asInt()).isEqualTo(4);
    assertThat(missed.get(0).get("right").asInt()).isEqualTo(2);
    assertThat(missed.get(0).get("explanation").asString()).startsWith("10% of 80 is 8");
    assertThat(missed.get(0).get("choices").size()).isEqualTo(4);
    assertThat(missed.get(1).get("yours").isNull()).isTrue();
    assertThat(review.get("score").asInt()).isEqualTo(2);
    assertThat(review.get("questions").asInt()).isEqualTo(5);
  }

  @Test
  void c3_d3_nothing_missed_means_nothing_to_retry() throws Exception {
    long id = start("ada");
    submit(id, answers(101, 2, 102, 2, 103, 2, 104, 2, 105, 2));
    assertThat(body(read("ada", "/attempts/" + id + "/review")).get("missed").size()).isZero();
    problem(send("ada", "/attempts/" + id + "/retry", ""), 409);
  }

  @Test
  void c4_no_review_and_no_retry_before_submitting() throws Exception {
    long id = start("ada");
    problem(read("ada", "/attempts/" + id + "/review"), 409);
    problem(send("ada", "/attempts/" + id + "/retry", ""), 409);
  }

  // --- D. Retry missed

  @Test
  void d1_d2_d3_retry_only_what_was_missed_until_nothing_is_left() throws Exception {
    long first = start("ada");
    submit(first, answers(101, 2, 102, 1, 104, 2, 105, 3));
    String before = read("ada", "/attempts/" + first + "/review").getContentAsString();
    var r = send("ada", "/attempts/" + first + "/retry", "");
    JsonNode second = body(r);
    assertThat(ids(second.get("questions"), "id")).containsExactly(102L, 103L, 105L);
    assertThat(second.get("retryOf").asLong()).isEqualTo(first);
    assertThat(r.getContentAsString().toLowerCase()).doesNotContain("explanation", "\"right\"");
    long id = second.get("id").asLong();
    // Questions that aren't part of the retry can't be answered in it.
    problem(send("ada", "/attempts/" + id + "/submit", answers(101, 2)), 400);
    assertThat(submit(id, answers(102, 2, 103, 2))).isEqualTo(2);
    JsonNode third = body(send("ada", "/attempts/" + id + "/retry", ""));
    assertThat(ids(third.get("questions"), "id")).containsExactly(105L);
    assertThat(submit(third.get("id").asLong(), answers(105, 2))).isEqualTo(1);
    problem(send("ada", "/attempts/" + third.get("id").asLong() + "/retry", ""), 409);
    assertThat(read("ada", "/attempts/" + first + "/review").getContentAsString())
        .isEqualTo(before);
  }

  @Test
  void d4_asking_twice_gives_the_same_retry() throws Exception {
    for (int round = 0; round < 10; round++) {
      long id = start("ada");
      submit(id, answers());
      Callable<Long> retry =
          () -> body(send("ada", "/attempts/" + id + "/retry", "")).get("id").asLong();
      assertThat(new HashSet<>(together(retry, retry, retry))).hasSize(1);
      assertThat(
              db.sql("SELECT count(*) FROM attempt WHERE retry_of = ?")
                  .param(id)
                  .query(Long.class)
                  .single())
          .isEqualTo(1);
    }
  }

  // --- E. Access

  @Test
  void e1_nothing_without_a_sign_in() throws Exception {
    long id = start("ada");
    for (String path : List.of("/me", "/quizzes", "/attempts/" + id, "/attempts/" + id + "/review", "/x")) {
      problem(web.perform(get("/api" + path)).andReturn().getResponse(), 401);
    }
    for (String path : List.of("/quizzes/1/attempts", "/attempts/" + id + "/submit")) {
      problem(web.perform(post("/api" + path).with(csrf())).andReturn().getResponse(), 401);
    }
  }

  @Test
  void e2_another_learners_attempt_looks_like_one_that_doesnt_exist() throws Exception {
    long hers = start("ada");
    long done = start("ada");
    submit(done, answers(101, 2));
    for (long id : List.of(hers, done)) {
      for (String path : List.of("", "/review")) {
        same(read("ben", "/attempts/" + id + path), read("ben", "/attempts/999999" + path));
      }
      for (String path : List.of("/submit", "/retry")) {
        same(
            send("ben", "/attempts/" + id + path, answers()),
            send("ben", "/attempts/999999" + path, answers()));
      }
    }
    assertThat(body(read("ada", "/attempts/" + hers)).get("submitted").asBoolean()).isFalse();
  }

  private void same(MockHttpServletResponse a, MockHttpServletResponse b) throws Exception {
    problem(a, 404);
    assertThat(a.getContentAsString()).isEqualTo(b.getContentAsString());
    assertThat(a.getStatus()).isEqualTo(b.getStatus());
  }

  @Test
  void e3_changes_need_a_token() throws Exception {
    long before = count("attempt");
    problem(
        web.perform(post("/api/quizzes/1/attempts").with(user("ada"))).andReturn().getResponse(),
        403);
    assertThat(count("attempt")).isEqualTo(before);
  }

  @Test
  void e4_signing_in_works_and_passwords_are_hashed() throws Exception {
    assertThat(db.sql("SELECT password FROM learner").query(String.class).list())
        .hasSize(2)
        .allMatch(p -> p.startsWith("$2"));
    problem(login("ada", "wrong"), 401);
    problem(login("nobody", "ada-demo"), 401);
    var session = new MockHttpSession();
    var r =
        web.perform(
                post("/api/login")
                    .session(session)
                    .with(csrf())
                    .param("username", "ada")
                    .param("password", "ada-demo"))
            .andReturn();
    assertThat(r.getResponse().getStatus()).isEqualTo(204);
    var mine = (MockHttpSession) r.getRequest().getSession();
    var me = web.perform(get("/api/me").session(mine)).andReturn().getResponse();
    assertThat(body(me).get("name").asString()).isEqualTo("ada");
  }

  private MockHttpServletResponse login(String name, String password) throws Exception {
    return web.perform(
            post("/api/login").with(csrf()).param("username", name).param("password", password))
        .andReturn()
        .getResponse();
  }

  // --- F. Errors

  @ParameterizedTest
  @ValueSource(strings = {"/attempts/abc", "/attempts/99999999999999999999"})
  void f1_strange_addresses_get_a_readable_error(String path) throws Exception {
    problem(read("ada", path), 400);
  }

  @Test
  void f1_unknown_addresses_and_methods_too() throws Exception {
    problem(read("ada", "/nothing"), 404);
    problem(read("ada", "/attempts/1/submit"), 405);
  }

  /** Runs all at the same moment. */
  @SafeVarargs
  private static <T> List<T> together(Callable<T>... jobs) throws Exception {
    var gate = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(jobs.length)) {
      var running = new ArrayList<java.util.concurrent.Future<T>>();
      for (Callable<T> job : jobs) {
        running.add(
            pool.submit(
                () -> {
                  gate.await();
                  return job.call();
                }));
      }
      gate.countDown();
      var out = new ArrayList<T>();
      for (var f : running) {
        out.add(f.get());
      }
      return out;
    }
  }
}
