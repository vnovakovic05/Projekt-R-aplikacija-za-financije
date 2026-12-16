package hr.osobnefinancije.auth;

import org.junit.jupiter.api.Test;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import hr.osobnefinancije.persistence.UserEntity;

import java.time.Instant;
import java.sql.SQLException;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfiguration.class, JwtConfiguration.class})
@TestPropertySource(properties = {
        "security.jwt.secret=unit-test-secret-with-at-least-32-bytes",
        "security.jwt.issuer=https://finance-api"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private AuthService authService;

    @Test
    void registerReturnsCreatedUserWithoutPasswordOrToken() throws Exception {
        UserEntity user = new UserEntity("Alice", "alice@example.com", "hashed-password", null);
        when(authService.register("Alice", "alice@example.com", "correct-horse")).thenReturn(user);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","name":"Alice","password":"correct-horse"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void registerRejectsInvalidEmailAndShortPassword() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email","name":"Alice","password":"short"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Unesite ispravnu email adresu."));

        verify(authService, never()).register(any(), any(), any());
    }

    @Test
    void registerExplainsWhenPasswordIsTooShort() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","name":"Alice","password":"short"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("Lozinka je prekratka. Mora imati najmanje 8 znakova."));

        verify(authService, never()).register(any(), any(), any());
    }

    @Test
    void registerReturnsConflictWhenEmailIsAlreadyRegistered() throws Exception {
        when(authService.register("Alice", "alice@example.com", "correct-horse"))
                .thenThrow(new AuthService.EmailAlreadyRegisteredException());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","name":"Alice","password":"correct-horse"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Email already registered"));
    }

    @Test
    void registerReturnsConflictForDatabaseEmailUniquenessRace() throws Exception {
        ConstraintViolationException cause = new ConstraintViolationException(
                "duplicate email",
                new SQLException("duplicate key", "23505"),
                "uq_users_email_normalized");
        when(authService.register("Alice", "alice@example.com", "correct-horse"))
                .thenThrow(new DataIntegrityViolationException("constraint violation", cause));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","name":"Alice","password":"correct-horse"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Email already registered"));
    }

    @Test
    void registerDoesNotReportUnrelatedDatabaseConstraintAsDuplicateEmail() throws Exception {
        ConstraintViolationException cause = new ConstraintViolationException(
                "duplicate category",
                new SQLException("duplicate key", "23505"),
                "uq_categories_user_name_type_normalized");
        when(authService.register("Alice", "alice@example.com", "correct-horse"))
                .thenThrow(new DataIntegrityViolationException("constraint violation", cause));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","name":"Alice","password":"correct-horse"}
                                """))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Request could not be completed"));
    }

    @Test
    void loginReturnsBearerTokenAndUserProfile() throws Exception {
        UserEntity user = new UserEntity("Alice", "alice@example.com", "hashed-password", null);
        when(authService.login("alice@example.com", "correct-horse"))
                .thenReturn(new AuthService.LoginResult("signed-token", 7200, user));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","password":"correct-horse"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("signed-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(7200))
                .andExpect(jsonPath("$.user.name").value("Alice"))
                .andExpect(jsonPath("$.user.email").value("alice@example.com"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void loginRejectsInvalidCredentials() throws Exception {
        when(authService.login("alice@example.com", "correct-horse"))
                .thenThrow(new AuthService.InvalidCredentialsException());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","password":"correct-horse"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid email or password"));
    }

    @Test
    void protectedRoutesRejectAnonymousRequests() throws Exception {
        mockMvc.perform(get("/api/private"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void protectedRoutesAcceptValidJwt() throws Exception {
        Instant now = Instant.now();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer("https://finance-api")
                        .subject("alice@example.com")
                        .issuedAt(now)
                        .expiresAt(now.plusSeconds(7200))
                        .build())).getTokenValue();

        mockMvc.perform(get("/api/private").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void protectedRoutesRejectInvalidAndExpiredJwt() throws Exception {
        mockMvc.perform(get("/api/private").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());

        Instant expiredAt = Instant.now().minusSeconds(60);
        String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer("https://finance-api")
                        .subject("alice@example.com")
                        .issuedAt(expiredAt.minusSeconds(7200))
                        .expiresAt(expiredAt)
                        .build())).getTokenValue();

        mockMvc.perform(get("/api/private").header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }
}
