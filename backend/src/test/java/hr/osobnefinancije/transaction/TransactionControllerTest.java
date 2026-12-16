package hr.osobnefinancije.transaction;

import hr.osobnefinancije.auth.AuthExceptionHandler;
import hr.osobnefinancije.auth.JwtConfiguration;
import hr.osobnefinancije.auth.SecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
@Import({
        SecurityConfiguration.class,
        JwtConfiguration.class,
        TransactionExceptionHandler.class,
        AuthExceptionHandler.class
})
@TestPropertySource(properties = {
        "security.jwt.secret=unit-test-secret-with-at-least-32-bytes",
        "security.jwt.issuer=https://finance-api"
})
class TransactionControllerTest {

    private static final Integer USER_ID = 42;
    private static final Integer CATEGORY_ID = 8;
    private static final TransactionResponse RESPONSE = new TransactionResponse(
            15,
            new BigDecimal("42.50"),
            "expense",
            "EUR",
            CATEGORY_ID,
            "Food",
            LocalDate.of(2026, 12, 8),
            "Lunch",
            OffsetDateTime.parse("2026-12-08T12:00:00Z"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactions;

    @Test
    void createReturnsCreatedResourceAndUsesAuthenticatedUser() throws Exception {
        when(transactions.create(eq(USER_ID), any(TransactionRequest.class))).thenReturn(RESPONSE);

        mockMvc.perform(post("/api/transactions")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 42.50,
                                  "categoryId": 8,
                                  "transactionDate": "2026-12-08",
                                  "description": "Lunch"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/transactions/15"))
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.type").value("expense"))
                .andExpect(jsonPath("$.currency").value("EUR"));

        verify(transactions).create(eq(USER_ID), any(TransactionRequest.class));
    }

    @Test
    void listAcceptsInclusiveDateAndCategoryFilters() throws Exception {
        when(transactions.list(
                USER_ID,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                CATEGORY_ID)).thenReturn(List.of(RESPONSE));

        mockMvc.perform(get("/api/transactions")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID)))
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-31")
                        .param("categoryId", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryName").value("Food"))
                .andExpect(jsonPath("$[0].transactionDate").value("2026-12-08"));

        verify(transactions).list(
                USER_ID,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                CATEGORY_ID);
    }

    @Test
    void getReturnsTransactionOrNotFound() throws Exception {
        when(transactions.get(USER_ID, 15)).thenReturn(RESPONSE);

        mockMvc.perform(get("/api/transactions/15")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(CATEGORY_ID));

        when(transactions.get(USER_ID, 99))
                .thenThrow(new TransactionService.TransactionNotFoundException());
        mockMvc.perform(get("/api/transactions/99")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Transaction not found"));
    }

    @Test
    void updateAndDeleteUseTheAuthenticatedUser() throws Exception {
        when(transactions.update(eq(USER_ID), eq(15), any(TransactionRequest.class))).thenReturn(RESPONSE);

        mockMvc.perform(put("/api/transactions/15")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 42.50,
                                  "categoryId": 8,
                                  "transactionDate": "2026-12-08",
                                  "currency": "EUR",
                                  "description": "Lunch"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(15));

        mockMvc.perform(delete("/api/transactions/15")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID))))
                .andExpect(status().isNoContent());

        verify(transactions).update(eq(USER_ID), eq(15), any(TransactionRequest.class));
        verify(transactions).delete(USER_ID, 15);
    }

    @Test
    void rejectsInvalidInputAndDateParameters() throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -1,
                                  "categoryId": 8,
                                  "transactionDate": "2026-12-08"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());

        mockMvc.perform(get("/api/transactions")
                        .with(jwt().jwt(jwt -> jwt.claim("userId", USER_ID)))
                        .param("startDate", "not-a-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid value for parameter: startDate"));

        verify(transactions, never()).create(any(), any());
    }

    @Test
    void transactionsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }
}
