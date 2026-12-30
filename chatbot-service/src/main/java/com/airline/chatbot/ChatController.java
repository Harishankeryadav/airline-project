package com.airline.chatbot;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ApiResult<ChatResponse> ask(@Valid @RequestBody ChatRequest request) {
        return ApiResult.ok("Answered", chatService.answer(request.question().trim()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResult<Object>> invalid(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().get(0).getDefaultMessage();
        return ResponseEntity.badRequest().body(ApiResult.fail("Validation failed", detail));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResult<Object>> unavailable(RuntimeException ex) {
        // bad request bodies are not RuntimeExceptions we own: let Spring map its own
        if (ex instanceof org.springframework.http.converter.HttpMessageNotReadableException) {
            return ResponseEntity.badRequest().body(ApiResult.fail("Bad request", "Malformed request body"));
        }
        log.warn("The assistant could not answer", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResult.fail("Service unavailable", "The assistant is unavailable right now, please try again"));
    }
}
