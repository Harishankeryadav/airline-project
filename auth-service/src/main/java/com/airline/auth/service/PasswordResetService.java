package com.airline.auth.service;

import com.airline.auth.dto.ForgotPasswordRequest;
import com.airline.auth.dto.ResetPasswordRequest;
import com.airline.auth.entity.User;
import com.airline.auth.exception.BadRequestException;
import com.airline.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class PasswordResetService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordResetEmailSender mail;
    private final String appBaseUrl;

    public PasswordResetService(JdbcTemplate jdbc, UserRepository users, PasswordEncoder encoder,
                                PasswordResetEmailSender mail,
                                @Value("${app.password-reset.base-url:http://localhost:5173}") String appBaseUrl) {
        this.jdbc = jdbc;
        this.users = users;
        this.encoder = encoder;
        this.mail = mail;
        this.appBaseUrl = appBaseUrl.replaceAll("/+$", "");
    }

    @Transactional
    public void requestReset(ForgotPasswordRequest request) {
        User user = users.findByEmailIgnoreCase(request.email().trim().toLowerCase()).orElse(null);
        if (user == null || !user.isEnabled()) return;

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = Instant.now();
        Instant expires = now.plus(20, ChronoUnit.MINUTES);
        String hash = sha256(token);
        jdbc.update("UPDATE password_reset_tokens SET used_at = ? WHERE user_id = ? AND used_at IS NULL",
                java.sql.Timestamp.from(now), user.getId());
        jdbc.update("INSERT INTO password_reset_tokens (user_id, token_hash, expires_at, created_at) VALUES (?, ?, ?, ?)",
                user.getId(), hash, java.sql.Timestamp.from(expires), java.sql.Timestamp.from(now));
        String url = appBaseUrl + "/?resetToken=" + token + "#/account";
        mail.send(user.getEmail(), url);
    }

    @Transactional
    public void reset(ResetPasswordRequest request) {
        String hash = sha256(request.token());
        var rows = jdbc.query("SELECT id, user_id FROM password_reset_tokens "
                        + "WHERE token_hash = ? AND used_at IS NULL AND expires_at > ?",
                (rs, row) -> new long[]{rs.getLong("id"), rs.getLong("user_id")},
                hash, java.sql.Timestamp.from(Instant.now()));
        if (rows.isEmpty()) throw new BadRequestException("This password reset link is invalid or has expired");
        long tokenId = rows.get(0)[0];
        long userId = rows.get(0)[1];
        int consumed = jdbc.update("UPDATE password_reset_tokens SET used_at = ? "
                        + "WHERE id = ? AND used_at IS NULL AND expires_at > ?",
                java.sql.Timestamp.from(Instant.now()), tokenId, java.sql.Timestamp.from(Instant.now()));
        if (consumed != 1) throw new IllegalArgumentException("This password reset link is invalid or has expired");
        User user = users.findById(userId).orElseThrow(
                () -> new IllegalArgumentException("This password reset link is invalid or has expired"));
        user.setPasswordHash(encoder.encode(request.newPassword()));
        users.save(user);
        jdbc.update("UPDATE password_reset_tokens SET used_at = ? WHERE user_id = ? AND used_at IS NULL",
                java.sql.Timestamp.from(Instant.now()), userId);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
