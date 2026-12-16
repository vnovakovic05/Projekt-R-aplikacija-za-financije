package hr.osobnefinancije.auth;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.hibernate.exception.ConstraintViolationException;

import java.sql.SQLException;
import java.util.Set;

@RestControllerAdvice
public class AuthExceptionHandler {

    private static final Set<String> EMAIL_UNIQUE_CONSTRAINTS =
            Set.of("users_email_key", "uq_users_email_normalized");

    @ExceptionHandler(AuthService.EmailAlreadyRegisteredException.class)
    ResponseEntity<ApiError> emailAlreadyRegistered() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("Email already registered"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrityViolation(DataIntegrityViolationException exception) {
        if (isEmailUniqueViolation(exception)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("Email already registered"));
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("Request could not be completed"));
    }

    @ExceptionHandler(AuthService.InvalidCredentialsException.class)
    ResponseEntity<ApiError> invalidCredentials() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError("Invalid email or password"));
    }

    @ExceptionHandler({
            AuthService.InvalidPasswordException.class,
            MethodArgumentNotValidException.class
    })
    ResponseEntity<ApiError> invalidRequest() {
        return ResponseEntity.badRequest().body(new ApiError("Invalid request"));
    }

    private static boolean isEmailUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())
                    && EMAIL_UNIQUE_CONSTRAINTS.contains(violation.getConstraintName())) {
                return true;
            }
            if (cause instanceof SQLException sqlException
                    && "23505".equals(sqlException.getSQLState())
                    && EMAIL_UNIQUE_CONSTRAINTS.stream()
                            .anyMatch(constraint -> sqlException.getMessage() != null
                                    && sqlException.getMessage().contains(constraint))) {
                return true;
            }
        }
        return false;
    }

    public record ApiError(String error) {
    }
}
