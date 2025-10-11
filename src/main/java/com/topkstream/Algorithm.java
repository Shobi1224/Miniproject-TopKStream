package com.topkstream;

import java.io.FileWriter;
import java.io.IOException;

public abstract class Algorithm {
    protected Statistics statistics = new Statistics();
    protected Timing timing = new Timing();
    protected int k;
    protected double windowSize;
    protected double currentTime;
    protected FileWriter perSetTimesWriter;
    protected long perSetStartTime;
    protected boolean timingEnabled;

    public Algorithm(int k, double windowSize, String perSetTimeFile) {
        this.k = k;
        this.windowSize = windowSize;
        this.timingEnabled = perSetTimeFile != null && !perSetTimeFile.isEmpty();

        if (timingEnabled) {
            try {
                perSetTimesWriter = new FileWriter(perSetTimeFile);
            } catch (IOException e) {
                throw new RuntimeException("Failed to open per-set timing file", e);
            }
        }
    }

    public abstract void addRecord(Record record);
    public abstract void contJoin();

    public double getWindowSize() { return windowSize; }
    public double getCurrentTime() { return currentTime; }
    public Statistics getStatistics() { return statistics; }
    public Timing getTiming() { return timing; }

    protected void perSetTimingStart() {
        if (timingEnabled) perSetStartTime = System.nanoTime();
    }

    protected void perSetTimingStop() {
        if (timingEnabled) {
            double timeMs = (System.nanoTime() - perSetStartTime) / 1_000_000.0;
            try {
                perSetTimesWriter.write(String.format("%.9f%n", timeMs));
                perSetTimesWriter.flush();
            } catch (IOException e) {
                throw new RuntimeException("Failed to write per-set time", e);
            }
        }
    }

    public void close() {
        if (perSetTimesWriter != null) {
            try { perSetTimesWriter.close(); } catch (IOException e) {}
        }
    }
}