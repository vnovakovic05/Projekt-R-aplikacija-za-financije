package hr.osobnefinancije.auth;

import hr.osobnefinancije.persistence.UserEntity;
import hr.osobnefinancije.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private static final String PASSWORD = "correct-horse";

    private final UserRepository users = mock(UserRepository.class);
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final JwtTokenService jwtTokenService = mock(JwtTokenService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);
    private final AuthService authService = new AuthService(users, passwordEncoder, jwtTokenService, clock);

    @Test
    void registerNormalizesEmailHashesPasswordAndStoresName() {
        when(users.findByNormalizedEmail("alice@example.com")).thenReturn(Optional.empty());
        when(users.save(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserEntity registered = authService.register(" Alice ", "Alice@Example.com", PASSWORD);

        assertEquals("Alice", registered.getName());
        assertEquals("alice@example.com", registered.getEmail());
        assertTrue(passwordEncoder.matches(PASSWORD, registered.getPasswordHash()));
        assertEquals(Instant.parse("2026-12-16T12:00:00Z"), registered.getCreatedAt().toInstant());
        verify(users).save(registered);
    }

    @Test
    void registerRejectsAnEmailThatAlreadyExists() {
        when(users.findByNormalizedEmail("alice@example.com"))
                .thenReturn(Optional.of(new UserEntity("Alice", "alice@example.com", "hash", null)));

        assertThrows(
                AuthService.EmailAlreadyRegisteredException.class,
                () -> authService.register("Alice", "ALICE@example.com", PASSWORD));

        verify(users, never()).save(any(UserEntity.class));
    }

    @Test
    void registerRejectsPasswordsLongerThanBcryptByteLimit() {
        String passwordOverLimit = "é".repeat(37);

        assertThrows(
                AuthService.InvalidPasswordException.class,
                () -> authService.register("Alice", "alice@example.com", passwordOverLimit));

        verify(users, never()).findByNormalizedEmail(any());
    }

    @Test
    void loginIssuesTokenForEmailAndPassword() {
        UserEntity user = new UserEntity(
                "Alice",
                "alice@example.com",
                passwordEncoder.encode(PASSWORD),
                null);
        when(users.findByNormalizedEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(jwtTokenService.issueFor(user)).thenReturn(new JwtTokenService.IssuedToken("token", 7200));

        AuthService.LoginResult result = authService.login(" ALICE@example.com ", PASSWORD);

        assertEquals("token", result.accessToken());
        assertEquals(7200, result.expiresIn());
        assertEquals(user, result.user());
        verify(jwtTokenService).issueFor(user);
    }

    @Test
    void loginReturnsSameFailureForUnknownEmailAndWrongPassword() {
        when(users.findByNormalizedEmail("missing@example.com")).thenReturn(Optional.empty());
        assertThrows(
                AuthService.InvalidCredentialsException.class,
                () -> authService.login("missing@example.com", PASSWORD));

        UserEntity user = new UserEntity("Alice", "alice@example.com", passwordEncoder.encode(PASSWORD), null);
        when(users.findByNormalizedEmail("alice@example.com")).thenReturn(Optional.of(user));
        assertThrows(
                AuthService.InvalidCredentialsException.class,
                () -> authService.login("alice@example.com", "wrong-password"));
    }
}
