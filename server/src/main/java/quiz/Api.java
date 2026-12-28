package quiz;

import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class Api {
  private final Attempts attempts;

  Api(Attempts attempts) {
    this.attempts = attempts;
  }

  record Submission(List<Attempts.Answer> answers) {}

  @GetMapping("/me")
  Views.Learner me(Principal who) {
    return new Views.Learner(who.getName());
  }

  @GetMapping("/quizzes")
  List<Views.QuizLine> quizzes() {
    return attempts.quizzes();
  }

  @PostMapping("/quizzes/{id}/attempts")
  @ResponseStatus(HttpStatus.CREATED)
  Views.Attempt start(Principal who, @PathVariable long id) {
    return attempts.start(who.getName(), id);
  }

  @GetMapping("/attempts/{id}")
  Views.Attempt show(Principal who, @PathVariable long id) {
    return attempts.show(who.getName(), id);
  }

  @PostMapping("/attempts/{id}/submit")
  Views.Result submit(Principal who, @PathVariable long id, @RequestBody Submission body) {
    if (body.answers == null) {
      throw Refused.bad("The answers are missing.");
    }
    return attempts.submit(who.getName(), id, body.answers);
  }

  @GetMapping("/attempts/{id}/review")
  Views.Review review(Principal who, @PathVariable long id) {
    return attempts.review(who.getName(), id);
  }

  @PostMapping("/attempts/{id}/retry")
  Views.Attempt retry(Principal who, @PathVariable long id) {
    return attempts.retry(who.getName(), id);
  }
}
