package com.airline.chatbot;

import java.util.ArrayList;
import java.util.List;

/** One chunk per "## " section, so each answer stays whole. Text before the first section is ignored. */
public final class FaqChunker {

    public record Chunk(String title, String text) {
    }

    private FaqChunker() {
    }

    public static List<Chunk> split(String markdown) {
        List<Chunk> chunks = new ArrayList<>();
        for (String section : ("\n" + markdown.replace("\r", "")).split("\n## ")) {
            int end = section.indexOf('\n');
            if (end < 0 || section.startsWith("# ") || section.startsWith("\n")) {
                continue;
            }
            String title = section.substring(0, end).trim();
            String body = section.substring(end).trim();
            if (!title.isEmpty() && !body.isEmpty()) {
                chunks.add(new Chunk(title, title + "\n" + body));
            }
        }
        return chunks;
    }
}
