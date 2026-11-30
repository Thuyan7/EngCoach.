package com.engcoach.auth;

import com.engcoach.auth.dto.AuthResponse;
import com.engcoach.auth.dto.ForgotPasswordRequest;
import com.engcoach.auth.dto.LoginRequest;
import com.engcoach.auth.dto.RegisterRequest;
import com.engcoach.auth.dto.ResetPasswordRequest;
import com.engcoach.common.EmailAlreadyRegisteredException;
import com.engcoach.common.InvalidCredentialsException;
import com.engcoach.common.InvalidOrExpiredResetTokenException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * S1: register(). S2 adds login(). Token validation on protected routes
 * (S3) is intentionally not implemented here yet — see
 * implementation-plan.md. S4 adds forgotPassword()/resetPassword().
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    // feature-specification.md §3 only says "time-limited"; 30 minutes is
    // an AI-proposed default, not a value taken from an approved source —
    // flagged in SLICE-S4-NOTES.md for human confirmation.
    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(30);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();
    // L1: only the dev profile turns this on (application-dev.yml); elsewhere the raw token is never logged.
    private final boolean logResetToken;
    // L4: hash compared against when the email is unknown, so that path costs
    // the same as a wrong password. It matches no real password.
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository,
                        PasswordEncoder passwordEncoder,
                        JwtService jwtService,
                        PasswordResetTokenRepository passwordResetTokenRepository,
                        @org.springframework.beans.factory.annotation.Value("${engcoach.auth.log-reset-token:false}")
                        boolean logResetToken) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.logResetToken = logResetToken;
        this.dummyPasswordHash = passwordEncoder.encode("l4-dummy-password-never-matches");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            // feature-specification.md §1: "Failure: email already registered"
            throw new EmailAlreadyRegisteredException(request.email());
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = new User(request.email(), passwordHash);
        try {
            user = userRepository.save(user);
        } catch (DataIntegrityViolationException ex) {
            // Finding R5: another request registered the same email between the check above and this
            // insert; the unique constraint on email stopped it. Same failure as the ordinary duplicate.
            throw new EmailAlreadyRegisteredException(request.email());
        }

        JwtService.IssuedToken issuedToken = jwtService.issueAccessToken(user.getId());
        return AuthResponse.bearer(issuedToken.token(), issuedToken.expiresAt());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        // feature-specification.md §2: "wrong email/password → generic error,
        // no field disclosure" — unknown email and wrong password must be
        // indistinguishable, so both paths throw the exact same exception.
        if (request.email() == null || request.password() == null) {
            throw new InvalidCredentialsException();
        }

        Optional<User> found = userRepository.findByEmailIgnoreCase(request.email());
        if (found.isEmpty()) {
            // L4: do the same hash work as for a wrong password.
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException();
        }
        User user = found.get();

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        JwtService.IssuedToken issuedToken = jwtService.issueAccessToken(user.getId());
        return AuthResponse.bearer(issuedToken.token(), issuedToken.expiresAt());
    }

    /**
     * feature-specification.md §3: "unregistered email -> same generic
     * confirmation message" — this method never reveals whether the email
     * exists. It only *acts* (creates a token) when the email matches a
     * real user; the caller returns the same response either way.
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        if (request.email() == null) {
            return;
        }

        Optional<User> user = userRepository.findByEmailIgnoreCase(request.email());
        if (user.isEmpty()) {
            return;
        }

        String rawToken = generateResetToken();
        Instant expiresAt = Instant.now().plus(RESET_TOKEN_TTL);
        passwordResetTokenRepository.save(
                new PasswordResetToken(hashToken(rawToken), user.get().getId(), expiresAt));

        // KNOWN GAP (see SLICE-S4-NOTES.md): no email provider is approved
        // in any ADR, so there is no real delivery mechanism yet. Logging
        // the raw token is a deliberate, clearly-flagged stand-in, not a
        // silent decision to skip delivery. Only the token's hash is ever
        // persisted (see PasswordResetToken) — this log line is the one
        // place the raw value is exposed at all, and since L1 only when
        // engcoach.auth.log-reset-token is true (the dev profile).
        if (!logResetToken) {
            return;
        }
        log.info("Password reset requested for user id {}. DEV-ONLY STAND-IN "
                        + "(no email provider approved yet, see SLICE-S4-NOTES.md): "
                        + "reset token = {}",
                user.get().getId(), rawToken);
    }

    /**
     * feature-specification.md §3: token is single-use and time-limited;
     * a successful reset makes the old password invalid (overwriting the
     * hash achieves this with no separate "invalidate" step needed).
     */
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        Instant now = Instant.now();

        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByTokenHash(hashToken(request.token()))
                .filter(t -> t.isUsable(now))
                .orElseThrow(InvalidOrExpiredResetTokenException::new);

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(InvalidOrExpiredResetTokenException::new);

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        resetToken.markUsed(now);

        userRepository.save(user);
        passwordResetTokenRepository.save(resetToken);
    }

    private String generateResetToken() {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    /**
     * SHA-256, not BCrypt: this token is already 256 bits of high-entropy
     * random data (unlike a user-chosen password), so a fast cryptographic
     * hash is enough to make the stored value useless on its own — BCrypt's
     * deliberate slowness defends against guessing a low-entropy human
     * password, which doesn't apply here.
     */
    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is a mandatory JDK algorithm; this can't happen.
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
