package dev.nero.gearloop;

import static dev.nero.gearloop.Contracts.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(Rule.class) ResponseEntity<Problem> rule(Rule e) { return ResponseEntity.status(e.status).body(new Problem(e.code,e.getMessage())); }
    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentNotValidException.class,MethodArgumentTypeMismatchException.class})
    ResponseEntity<Problem> invalid(Exception e) { return ResponseEntity.badRequest().body(new Problem("INVALID_INPUT","Check required fields, UUIDs and ISO dates")); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Problem> conflict(Exception e) { return ResponseEntity.status(409).body(new Problem("WRITE_CONFLICT","Conflicting request; refresh and retry using the same request ID")); }
}
