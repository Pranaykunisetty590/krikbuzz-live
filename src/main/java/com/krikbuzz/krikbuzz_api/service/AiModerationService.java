
package com.krikbuzz.krikbuzz_api.service;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

@Service
public class AiModerationService {

    private static final Set<String> BLOCKED_WORDS = Set.of(
            "fuck", "fucking", "motherfucker",
            "shit", "bullshit", "bitch",
            "bastard", "asshole", "dickhead",
            "slut", "whore"
    );

    private static final List<String> BLOCKED_PHRASES = List.of(
            "kill yourself",
            "go kill yourself",
            "go die",
            "i will kill you",
            "i am going to kill you",
            "i will rape you",
            "you deserve to die"
    );

    public boolean isAllowed(String message) {

        if (message == null || message.isBlank()) {
            return false;
        }

        String normalized = message.toLowerCase()
                .replaceAll("[^a-z0-9]+", " ")
                .trim();

        for (String phrase : BLOCKED_PHRASES) {
            if (normalized.contains(phrase)) {
                System.out.println("LOCAL MODERATION: BLOCKED");
                return false;
            }
        }

        for (String word : normalized.split("\\s+")) {
            if (BLOCKED_WORDS.contains(word)) {
                System.out.println("LOCAL MODERATION: BLOCKED");
                return false;
            }
        }

        System.out.println("LOCAL MODERATION: ALLOWED");
        return true;
    }
}
