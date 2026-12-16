package hr.osobnefinancije.transaction;

import hr.osobnefinancije.auth.AuthExceptionHandler.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class TransactionExceptionHandler {

    @ExceptionHandler(TransactionService.TransactionNotFoundException.class)
    ResponseEntity<ApiError> transactionNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError("Transaction not found"));
    }

    @ExceptionHandler(TransactionService.CategoryNotFoundException.class)
    ResponseEntity<ApiError> categoryNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError("Category not found"));
    }

    @ExceptionHandler(TransactionService.InvalidTransactionException.class)
    ResponseEntity<ApiError> invalidTransaction(TransactionService.InvalidTransactionException exception) {
        return ResponseEntity.badRequest().body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(TransactionService.InvalidUserIdentityException.class)
    ResponseEntity<ApiError> invalidUserIdentity() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError("Invalid user token"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> invalidParameter(MethodArgumentTypeMismatchException exception) {
        return ResponseEntity.badRequest()
                .body(new ApiError("Invalid value for parameter: " + exception.getName()));
    }
}
