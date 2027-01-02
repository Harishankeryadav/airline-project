package com.airline.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class PasswordResetEmailSender {
    private final RestClient client;
    private final String apiKey;
    private final String from;

    public PasswordResetEmailSender(RestClient.Builder builder,
                                    @Value("${app.mail.api-key:}") String apiKey,
                                    @Value("${app.mail.from:onboarding@resend.dev}") String from) {
        this.client = builder.baseUrl("https://api.resend.com").build();
        this.apiKey = apiKey;
        this.from = from;
    }

    public void send(String recipient, String resetUrl) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("RESEND_API_KEY is not configured for auth-service");
        }
        String body = "We received a request to reset your Airline account password.\n\n"
                + "Use this link within 20 minutes to choose a new password:\n" + resetUrl
                + "\n\nIf you did not request this, you can ignore this email.";
        client.post().uri("/emails").contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + apiKey)
                .body(Map.of("from", from, "to", List.of(recipient),
                        "subject", "Reset your Airline account password", "text", body))
                .retrieve().toBodilessEntity();
    }
}
