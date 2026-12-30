package com.airline.chatbot;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "question is required")
        @Size(max = 500, message = "question must be at most 500 characters")
        String question) {
}
