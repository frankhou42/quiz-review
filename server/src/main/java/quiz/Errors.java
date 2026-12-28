package quiz;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Every error as `{"message": …}` (F1), also for addresses that no controller handles. */
@RestControllerAdvice
class Errors {
  private static final Logger log = LoggerFactory.getLogger(Errors.class);

  @ExceptionHandler
  ResponseEntity<Views.Problem> refused(Refused e) {
    return ResponseEntity.status(e.status).body(new Views.Problem(e.getMessage()));
  }

  @ExceptionHandler({
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class
  })
  ResponseEntity<Views.Problem> unreadable(Exception e) {
    return ResponseEntity.badRequest().body(new Views.Problem("This request can't be read."));
  }

  @ExceptionHandler
  ResponseEntity<Views.Problem> unexpected(Exception e) {
    if (e instanceof ErrorResponse r) { // a wrong method or media type, for example
      return ResponseEntity.status(r.getStatusCode())
          .body(new Views.Problem("This request isn't possible."));
    }
    log.error("unexpected", e);
    return ResponseEntity.internalServerError()
        .body(new Views.Problem("Something went wrong on our side. Please try again."));
  }
}
