package quiz;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Taking, scoring, reviewing and retrying. Every method checks whose attempt it is (E2). */
@Service
public class Attempts {
  private final JdbcClient db;

  Attempts(JdbcClient db) {
    this.db = db;
  }

  record Answer(long questionId, Integer choice) {}

  private record Row(long id, long quizId, String title, Long retryOf, Integer score) {}

  private record Asked(long id, String text, String explanation, int right, Integer chosen) {}

  public List<Views.QuizLine> quizzes() {
    return db.sql(
            """
            SELECT q.id, q.title, count(*) AS questions
            FROM quiz q JOIN question n ON n.quiz_id = q.id
            GROUP BY q.id, q.title ORDER BY q.id""")
        .query(Views.QuizLine.class)
        .list();
  }

  @Transactional
  public Views.Attempt start(String learner, long quiz) {
    if (db.sql("SELECT count(*) FROM quiz WHERE id = ?").param(quiz).query(Long.class).single()
        == 0) {
      throw new Refused(HttpStatus.NOT_FOUND, "This quiz doesn't exist.");
    }
    long id = insert(learner, quiz, null);
    db.sql(
            "INSERT INTO attempt_question (attempt_id, question_id)"
                + " SELECT ?, id FROM question WHERE quiz_id = ?")
        .params(id, quiz)
        .update();
    return show(learner, id);
  }

  @Transactional(readOnly = true)
  public Views.Attempt show(String learner, long id) {
    Row a = find(learner, id, false);
    Map<Long, List<Views.Choice>> choices = choices(id);
    return new Views.Attempt(
        a.id,
        a.title,
        a.retryOf,
        a.score != null,
        asked(id).stream()
            .map(q -> new Views.Question(q.id, q.text, choices.get(q.id)))
            .toList());
  }

  /** The first submission counts. The row lock makes a second one wait and then see it (B3). */
  @Transactional
  public Views.Result submit(String learner, long id, List<Answer> answers) {
    Row a = find(learner, id, true);
    List<Asked> asked = asked(id);
    if (a.score != null) {
      return new Views.Result(id, a.score, asked.size());
    }
    Map<Long, List<Views.Choice>> choices = choices(id);
    Map<Long, Integer> chosen = new HashMap<>();
    for (Answer answer : answers) {
      if (answer == null || !choices.containsKey(answer.questionId)) {
        throw Refused.bad("One of the answers belongs to a question that isn't in this quiz.");
      }
      if (chosen.containsKey(answer.questionId)) {
        throw Refused.bad("There are two answers to the same question.");
      }
      if (answer.choice != null
          && choices.get(answer.questionId).stream().noneMatch(c -> c.place() == answer.choice)) {
        throw Refused.bad("One of the answers isn't a choice of its question.");
      }
      chosen.put(answer.questionId, answer.choice);
    }
    int score = 0;
    for (Asked q : asked) {
      Integer choice = chosen.get(q.id);
      if (choice != null) {
        db.sql("UPDATE attempt_question SET chosen = ? WHERE attempt_id = ? AND question_id = ?")
            .params(choice, id, q.id)
            .update();
        if (choice == q.right) {
          score++;
        }
      }
    }
    db.sql("UPDATE attempt SET score = ?, submitted_at = ? WHERE id = ?")
        .params(score, OffsetDateTime.now(), id)
        .update();
    return new Views.Result(id, score, asked.size());
  }

  @Transactional(readOnly = true)
  public Views.Review review(String learner, long id) {
    Row a = find(learner, id, false);
    if (a.score == null) {
      throw Refused.conflict("Submit this quiz first, then you can review it.");
    }
    Map<Long, List<Views.Choice>> choices = choices(id);
    List<Asked> asked = asked(id);
    List<Views.Missed> missed =
        missed(asked).stream()
            .map(
                q ->
                    new Views.Missed(
                        q.id, q.text, choices.get(q.id), q.chosen, q.right, q.explanation))
            .toList();
    return new Views.Review(id, a.title, a.retryOf, a.score, asked.size(), missed);
  }

  /** The row lock on the old attempt makes a second request wait and find the first retry (D4). */
  @Transactional
  public Views.Attempt retry(String learner, long id) {
    Row a = find(learner, id, true);
    if (a.score == null) {
      throw Refused.conflict("Submit this quiz first, then you can retry what you missed.");
    }
    List<Asked> missed = missed(asked(id));
    if (missed.isEmpty()) {
      throw Refused.conflict("You missed nothing, so there is nothing to retry.");
    }
    var before =
        db.sql("SELECT id FROM attempt WHERE retry_of = ?").param(id).query(Long.class).optional();
    if (before.isPresent()) {
      return show(learner, before.get());
    }
    long next = insert(learner, a.quizId, id);
    for (Asked q : missed) {
      db.sql("INSERT INTO attempt_question (attempt_id, question_id) VALUES (?, ?)")
          .params(next, q.id)
          .update();
    }
    return show(learner, next);
  }

  private static List<Asked> missed(List<Asked> asked) {
    return asked.stream().filter(q -> q.chosen == null || q.chosen != q.right).toList();
  }

  private Row find(String learner, long id, boolean lock) {
    if (lock) {
      db.sql("SELECT id FROM attempt WHERE id = ? FOR UPDATE").param(id).query(Long.class).list();
    }
    return db.sql(
            """
            SELECT a.id, a.quiz_id, q.title, a.retry_of, a.score
            FROM attempt a JOIN quiz q ON q.id = a.quiz_id JOIN learner l ON l.id = a.learner_id
            WHERE a.id = ? AND l.name = ?""")
        .params(id, learner)
        .query(Row.class)
        .optional()
        .orElseThrow(Refused::noSuchAttempt);
  }

  private long insert(String learner, long quiz, Long retryOf) {
    var key = new GeneratedKeyHolder();
    db.sql(
            "INSERT INTO attempt (learner_id, quiz_id, retry_of)"
                + " SELECT id, :quiz, CAST(:retryOf AS BIGINT) FROM learner WHERE name = :name")
        .param("quiz", quiz)
        .param("retryOf", retryOf)
        .param("name", learner)
        .update(key, "id");
    return key.getKeyAs(Long.class);
  }

  private List<Asked> asked(long attempt) {
    return db.sql(
            """
            SELECT q.id, q.text, q.explanation, q.right_choice AS "right", a.chosen
            FROM attempt_question a JOIN question q ON q.id = a.question_id
            WHERE a.attempt_id = ? ORDER BY q.place""")
        .param(attempt)
        .query(Asked.class)
        .list();
  }

  private Map<Long, List<Views.Choice>> choices(long attempt) {
    Map<Long, List<Views.Choice>> out = new HashMap<>();
    db.sql(
            """
            SELECT c.question_id, c.place, c.text
            FROM attempt_question a JOIN choice c ON c.question_id = a.question_id
            WHERE a.attempt_id = ? ORDER BY c.question_id, c.place""")
        .param(attempt)
        .query(
            (r, n) ->
                out.computeIfAbsent(r.getLong(1), k -> new ArrayList<>())
                    .add(new Views.Choice(r.getInt(2), r.getString(3))))
        .list();
    return out;
  }
}
