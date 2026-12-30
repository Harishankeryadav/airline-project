package com.airline.chatbot;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceTest {

    private final VectorStore store = mock(VectorStore.class);
    private final ChatModel model = mock(ChatModel.class);
    private final ChatService service = new ChatService(store, model, new ClassPathResource("faq.md"), 0.5);

    @Test
    void doesNotAskTheModelWhenNothingMatches() {
        when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        ChatResponse response = service.answer("Who won the match?");

        assertEquals(ChatService.NO_ANSWER, response.answer());
        verify(model, never()).call(any(Message.class), any(Message.class));
    }

    @Test
    void answersFromTheMatchesAndIndexesOnlyOnce() {
        when(store.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(new Document("Open My bookings", Map.of("title", "Cancelling"))));
        when(model.call(any(Message.class), any(Message.class))).thenReturn("Open My bookings.");

        service.answer("How do I cancel?");
        ChatResponse response = service.answer("How do I cancel?");

        assertEquals("Open My bookings.", response.answer());
        assertEquals(List.of("Cancelling"), response.sources());
        verify(store, times(1)).add(any());
    }
}
