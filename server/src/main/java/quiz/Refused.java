package quiz;

import org.springframework.http.HttpStatus;

/** A request that can't be done. The message is shown to the learner. */
public class Refused extends RuntimeException {
  final HttpStatus status;

  Refused(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  static Refused noSuchAttempt() {
    return new Refused(HttpStatus.NOT_FOUND, "This attempt doesn't exist.");
  }

  static Refused bad(String message) {
    return new Refused(HttpStatus.BAD_REQUEST, message);
  }

  static Refused conflict(String message) {
    return new Refused(HttpStatus.CONFLICT, message);
  }
}
