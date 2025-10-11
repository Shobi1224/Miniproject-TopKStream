package com.topkstream;

import java.util.List;

public class Similarity {

    public static double jaccard(List<Long> a, List<Long> b) {
        int overlap = computeOverlap(a, b, 0, 0, 0);
        return (double) overlap / (a.size() + b.size() - overlap);
    }

    public static double upperBoundProbe(int setLen, int probePos) {
        int remainOverlap = setLen - probePos;
        return (double) remainOverlap / setLen;
    }

    public static int minOverlap(int len1, int len2, double threshold) {
        return (int) Math.ceil(threshold * (len1 + len2) / (1 + threshold));
    }

    // Positional filter version - with early termination
    public static int computeOverlapPosFilter(List<Long> r1, List<Long> r2,
                                              int minOverlap, int posr1, int posr2,
                                              int foundOverlap) {
        int maxr1 = r1.size() - posr1 + foundOverlap;
        int maxr2 = r2.size() - posr2 + foundOverlap;
        int i1 = posr1, i2 = posr2;

        // Phase 1: Check if we can reach minOverlap
        while (maxr1 >= minOverlap && maxr2 >= minOverlap && foundOverlap < minOverlap) {
            if (i1 >= r1.size() || i2 >= r2.size()) break;

            long t1 = r1.get(i1), t2 = r2.get(i2);
            if (t1 == t2) {
                foundOverlap++;
                i1++;
                i2++;
            } else if (t1 < t2) {
                i1++;
                maxr1--;
            } else {
                i2++;
                maxr2--;
            }
        }

        // Early termination: can't reach minOverlap
        if (maxr1 < minOverlap || maxr2 < minOverlap) return 0;

        // Phase 2: Continue to find actual overlap
        while (i1 < r1.size() && i2 < r2.size()) {
            long t1 = r1.get(i1), t2 = r2.get(i2);
            if (t1 == t2) {
                foundOverlap++;
                i1++;
                i2++;
            } else if (t1 < t2) {
                i1++;
            } else {
                i2++;
            }
        }
        return foundOverlap;
    }

    // Standard overlap computation (no positional filter)
    public static int computeOverlap(List<Long> r1, List<Long> r2,
                                     int posr1, int posr2, int foundOverlap) {
        int i1 = posr1, i2 = posr2;

        while (i1 < r1.size() && i2 < r2.size()) {
            long t1 = r1.get(i1), t2 = r2.get(i2);
            if (t1 == t2) {
                foundOverlap++;
                i1++;
                i2++;
            } else if (t1 < t2) {
                i1++;
            } else {
                i2++;
            }
        }
        return foundOverlap;
    }
}