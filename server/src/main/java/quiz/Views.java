package quiz;

import java.util.List;

/** What the browser gets. `Question` has no right answer on purpose (A2). */
public interface Views {
  record Learner(String name) {}

  record QuizLine(long id, String title, int questions) {}

  record Choice(int place, String text) {}

  record Question(long id, String text, List<Choice> choices) {}

  record Attempt(
      long id, String title, Long retryOf, boolean submitted, List<Question> questions) {}

  record Result(long attemptId, int score, int questions) {}

  /** `yours` is null for a skipped question. */
  record Missed(
      long questionId,
      String text,
      List<Choice> choices,
      Integer yours,
      int right,
      String explanation) {}

  record Review(
      long attemptId, String title, Long retryOf, int score, int questions, List<Missed> missed) {}

  record Problem(String message) {}
}
