package quiz;

import tools.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Loads the made-up quizzes and two demo learners into an empty database. */
@Component
public class Seed implements ApplicationRunner {
  private final JdbcClient db;
  private final PasswordEncoder passwords;
  private final ObjectMapper json;

  Seed(JdbcClient db, PasswordEncoder passwords, ObjectMapper json) {
    this.db = db;
    this.passwords = passwords;
    this.json = json;
  }

  /** `right` is the place of the right choice, counted from 1. */
  record Item(String text, List<String> choices, int right, String explanation) {}

  record Quiz(long id, String title, List<Item> questions) {}

  @Override
  @Transactional
  public void run(ApplicationArguments args) throws IOException {
    if (db.sql("SELECT count(*) FROM quiz").query(Long.class).single() > 0) {
      return;
    }
    for (String name : List.of("ada", "ben")) {
      db.sql("INSERT INTO learner (name, password) VALUES (?, ?)")
          .params(name, passwords.encode(name + "-demo"))
          .update();
    }
    for (var file :
        new PathMatchingResourcePatternResolver().getResources("classpath:quizzes/*.json")) {
      try (var in = file.getInputStream()) {
        add(json.readValue(in, Quiz.class));
      }
    }
  }

  private void add(Quiz quiz) {
    db.sql("INSERT INTO quiz (id, title) VALUES (?, ?)").params(quiz.id, quiz.title).update();
    int place = 0;
    for (Item q : quiz.questions) {
      place++;
      long id = quiz.id * 100 + place;
      if (q.right < 1 || q.right > q.choices.size()) {
        throw new IllegalStateException("question " + id + " has no right choice");
      }
      db.sql(
              "INSERT INTO question (id, quiz_id, place, text, explanation, right_choice)"
                  + " VALUES (?, ?, ?, ?, ?, ?)")
          .params(id, quiz.id, place, q.text, q.explanation, q.right)
          .update();
      for (int i = 0; i < q.choices.size(); i++) {
        db.sql("INSERT INTO choice (question_id, place, text) VALUES (?, ?, ?)")
            .params(id, i + 1, q.choices.get(i))
            .update();
      }
    }
  }
}
