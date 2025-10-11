package com.topkstream;

import java.util.*;

public class Timing {
    private Map<String, Long> intervals = new LinkedHashMap<>();
    private Map<String, Long> starts = new HashMap<>();

    public void start(String name) {
        starts.put(name, System.nanoTime());
    }

    public void stop(String name) {
        long duration = (System.nanoTime() - starts.getOrDefault(name, 0L)) / 1_000_000;
        intervals.merge(name, duration, Long::sum);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("Timings:\n");
        intervals.forEach((k, v) -> sb.append(String.format("%16s %14d ms\n", k, v)));
        return sb.toString();
    }
}