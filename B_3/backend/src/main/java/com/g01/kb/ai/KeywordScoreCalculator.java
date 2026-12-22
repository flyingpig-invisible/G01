package com.g01.kb.ai;

import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/**
 * 关键词重合度打分：AI 不可用时的降级检索方案
 */
@Component
public class KeywordScoreCalculator {

    public double score(String query, String content) {
        if (query == null || content == null || query.isBlank() || content.isBlank()) {
            return 0;
        }
        Set<String> queryTokens = tokenize(query);
        if (queryTokens.isEmpty()) {
            return 0;
        }
        long hit = queryTokens.stream().filter(content::contains).count();
        return (double) hit / queryTokens.size();
    }

    private Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        StringBuilder current = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                current.append(c);
            } else {
                if (current.length() >= 2) {
                    tokens.add(current.toString());
                }
                current.setLength(0);
            }
        }
        if (current.length() >= 2) {
            tokens.add(current.toString());
        }
        if (tokens.isEmpty()) {
            tokens.add(text.trim());
        }
        return tokens;
    }
}