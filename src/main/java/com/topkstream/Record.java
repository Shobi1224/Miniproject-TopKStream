package com.topkstream;

import java.util.*;

public class Record {
    private List<Long> tokens;
    private double startTime;
    private double endTime;

    public Record(List<Long> tokens, double startTime) {
        this.tokens = new ArrayList<>(tokens);
        Collections.sort(this.tokens);
        this.startTime = startTime;
    }

    public List<Long> getTokens() { return tokens; }
    public double getStartTime() { return startTime; }
    public double getEndTime() { return endTime; }
    public void setEndTime(double endTime) { this.endTime = endTime; }
}