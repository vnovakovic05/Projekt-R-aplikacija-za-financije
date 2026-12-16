package hr.osobnefinancije.auth;

import hr.osobnefinancije.persistence.UserEntity;
import hr.osobnefinancije.persistence.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

@Service
public class AuthService {

    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final Clock clock;

    public AuthService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.clock = clock;
    }

    @Transactional
    public UserEntity register(String name, String email, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
            throw new InvalidPasswordException();
        }

        String normalizedEmail = normalizeEmail(email);
        if (users.findByNormalizedEmail(normalizedEmail).isPresent()) {
            throw new EmailAlreadyRegisteredException();
        }

        UserEntity user = new UserEntity(
                name.strip(),
                normalizedEmail,
                passwordEncoder.encode(password),
                OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public LoginResult login(String email, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
            throw new InvalidCredentialsException();
        }

        UserEntity user = users.findByNormalizedEmail(normalizeEmail(email))
                .filter(candidate -> passwordEncoder.matches(password, candidate.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        JwtTokenService.IssuedToken token = jwtTokenService.issueFor(user);
        return new LoginResult(token.accessToken(), token.expiresIn(), user);
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public record LoginResult(String accessToken, long expiresIn, UserEntity user) {
    }

    public static class EmailAlreadyRegisteredException extends RuntimeException {
    }

    public static class InvalidCredentialsException extends RuntimeException {
    }

    public static class InvalidPasswordException extends RuntimeException {
    }
}
