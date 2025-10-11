package com.topkstream;

import java.util.*;

interface Tokenizer {
    List<Long> tokenize(String line);
    void setTime(double time, double windowSize);
}

// For raw integer input
class IntegerTokenizer implements Tokenizer {
    @Override
    public List<Long> tokenize(String line) {
        List<Long> tokens = new ArrayList<>();
        for (String part : line.trim().split("\\s+")) {
            if (!part.isEmpty()) {
                try {
                    tokens.add(Long.parseLong(part));
                } catch (NumberFormatException e) {
                    // Skip invalid tokens
                }
            }
        }
        return tokens;
    }

    @Override
    public void setTime(double time, double windowSize) {}
}

// Whitespace tokenizer with occurrence tracking (matches C++ add_string_records)
class WhitespaceTokenizer implements Tokenizer {
    private Map<String, Long> curMap = new HashMap<>();
    private Map<String, Long> lastMap = new HashMap<>();
    private long dec = Integer.MAX_VALUE - 2L;
    private double lastMapSwitch = 0;

    @Override
    public List<Long> tokenize(String line) {
        List<Long> tokens = new ArrayList<>();
        Map<String, Integer> tokenPerSetCounter = new HashMap<>();

        for (String part : line.trim().split("\\s+")) {
            if (!part.isEmpty()) {
                int occurrence = tokenPerSetCounter.getOrDefault(part, 0);
                tokenPerSetCounter.put(part, occurrence + 1);

                String tokenKey = part + "_" + occurrence;

                Long candTokenInt = lastMap.get(tokenKey);
                if (candTokenInt == null) candTokenInt = dec;

                Long uniqueTokenInt = curMap.get(tokenKey);
                if (uniqueTokenInt == null) {
                    if (lastMap.get(tokenKey) == null) {
                        uniqueTokenInt = dec;
                        dec--;
                    } else {
                        uniqueTokenInt = candTokenInt;
                    }
                    curMap.put(tokenKey, uniqueTokenInt);
                }
                tokens.add(uniqueTokenInt);
            }
        }
        return tokens;
    }

    @Override
    public void setTime(double currentTime, double windowSize) {
        if (lastMapSwitch + windowSize < currentTime) {
            lastMapSwitch = currentTime;
            lastMap.clear();
            Map<String, Long> tmp = curMap;
            curMap = lastMap;
            lastMap = tmp;
        }
    }
}

// Q-gram tokenizer
class QGramTokenizer implements Tokenizer {
    private final int q;
    private Map<String, Long> tokenMap = new HashMap<>();
    private long nextId = 0;

    public QGramTokenizer(int q) { this.q = q; }

    @Override
    public List<Long> tokenize(String line) {
        List<Long> tokens = new ArrayList<>();
        String padded = "#" + line.replaceAll("\\s+", "") + "#";
        for (int i = 0; i <= padded.length() - q; i++) {
            tokens.add(tokenMap.computeIfAbsent(padded.substring(i, i + q), k -> nextId++));
        }
        return tokens;
    }

    @Override
    public void setTime(double time, double windowSize) {}
}