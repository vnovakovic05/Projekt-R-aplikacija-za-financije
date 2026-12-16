package hr.osobnefinancije.transaction;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactions;

    public TransactionController(TransactionService transactions) {
        this.transactions = transactions;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TransactionRequest request) {
        TransactionResponse response = transactions.create(userId(jwt), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public List<TransactionResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) Integer categoryId) {
        return transactions.list(userId(jwt), startDate, endDate, categoryId);
    }

    @GetMapping("/{transactionId}")
    public TransactionResponse get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Integer transactionId) {
        return transactions.get(userId(jwt), transactionId);
    }

    @PutMapping("/{transactionId}")
    public TransactionResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Integer transactionId,
            @Valid @RequestBody TransactionRequest request) {
        return transactions.update(userId(jwt), transactionId, request);
    }

    @DeleteMapping("/{transactionId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Integer transactionId) {
        transactions.delete(userId(jwt), transactionId);
        return ResponseEntity.noContent().build();
    }

    private static Integer userId(Jwt jwt) {
        Object claim = jwt.getClaims().get("userId");
        if (claim instanceof Number value && value.intValue() > 0) {
            return value.intValue();
        }
        throw new TransactionService.InvalidUserIdentityException();
    }
}
