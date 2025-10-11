package com.topkstream;

import java.io.*;
import java.util.*;

public class TopKReporter {
    private FileWriter writer;
    private final int reportOnly;
    private final int k;
    private Map<Pair, PairInfo> resultPairs = new HashMap<>();
    private int outOfTiesCount = 0;

    static class Pair {
        final int first, second;
        Pair(int a, int b) {
            first = Math.max(a, b);
            second = Math.min(a, b);
        }
        public boolean equals(Object o) {
            if (!(o instanceof Pair)) return false;
            Pair p = (Pair) o;
            return first == p.first && second == p.second;
        }
        public int hashCode() { return 31 * first + second; }
    }

    static class PairInfo implements Comparable<PairInfo> {
        double similarity;
        int firstWindow, lastWindow;
        int maxRank = Integer.MAX_VALUE;
        int maxTieRank = Integer.MAX_VALUE;
        Pair key;

        PairInfo(Pair key, double sim, int win) {
            this.key = key;
            this.similarity = sim;
            this.firstWindow = this.lastWindow = win;
        }

        public int compareTo(PairInfo o) {
            if (similarity != o.similarity) return Double.compare(similarity, o.similarity);
            if (firstWindow != o.firstWindow) return Integer.compare(firstWindow, o.firstWindow);
            return Integer.compare(lastWindow, o.lastWindow);
        }
    }

    public TopKReporter(String file, int reportOnly, int k) {
        this.reportOnly = reportOnly;
        this.k = k;
        if (file != null && !file.isEmpty()) {
            try {
                writer = new FileWriter(file);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    public void report(List<SetPair> pairs, int currentWindow) {
        if (writer == null) return;

        int count = 0;
        int lastTieStart = 1;
        boolean tieMode = false;
        double curTieSim = -1;

        for (SetPair p : pairs) {
            count++;

            if (tieMode && p.getSimilarity() != curTieSim) break;

            if (p.getSimilarity() != curTieSim) {
                lastTieStart = count;
            }

            Pair key = new Pair(p.getSet1Id(), p.getSet2Id());
            PairInfo info = resultPairs.get(key);
            if (info == null) {
                info = new PairInfo(key, p.getSimilarity(), currentWindow);
                resultPairs.put(key, info);
            } else {
                info.lastWindow = currentWindow;
            }
            info.maxRank = Math.min(info.maxRank, count);
            info.maxTieRank = Math.min(info.maxTieRank, lastTieStart);

            if (count == k) {
                if (tieMode) outOfTiesCount++;
                break;
            }

            if (count == reportOnly) {
                tieMode = true;
                curTieSim = p.getSimilarity();
            }
        }
    }

    public void close() {
        if (writer != null) {
            try {
                List<PairInfo> sorted = new ArrayList<>(resultPairs.values());
                Collections.sort(sorted);

                for (PairInfo info : sorted) {
                    writer.write(String.format("%d %d %.20f %d %d %d %d%n",
                            info.key.first, info.key.second, info.similarity,
                            info.firstWindow, info.lastWindow,
                            info.maxRank, info.maxTieRank));
                }
                writer.write("out of ties " + outOfTiesCount + " times\n");
                writer.close();
            } catch (IOException e) {}
        }
    }
}