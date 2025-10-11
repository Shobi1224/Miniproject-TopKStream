package com.topkstream;

import java.util.*;

interface Skyband {
    void update(List<SetPair> candidates);
    double threshold(double endTime);
    void purge(double currentTime);
    List<SetPair> getTopK(int k);
    void removePairsInvolving(int id);
    int size();
}

// =============================================================================
// Naive Skyband - stores all pairs, no pruning
// =============================================================================
class NaiveSkyband implements Skyband {
    private TreeSet<SetPair> joinPairs = new TreeSet<>();
    private Statistics statistics;

    public NaiveSkyband(Statistics statistics) {
        this.statistics = statistics;
    }

    public void update(List<SetPair> candidates) {
        statistics.addStockAdd(candidates.size());
        joinPairs.addAll(candidates);
        statistics.recordStockSize(joinPairs.size());
    }

    public double threshold(double endTime) {
        return 0.0;
    }

    public void purge(double currentTime) {
        joinPairs.removeIf(p -> p.getEndTime() <= currentTime);
    }

    public List<SetPair> getTopK(int k) {
        List<SetPair> result = new ArrayList<>();
        int i = 0;
        for (SetPair p : joinPairs) {
            if (i++ >= k) break;
            result.add(p);
        }
        return result;
    }

    public void removePairsInvolving(int id) {
        joinPairs.removeIf(p -> p.involves(id));
    }

    public int size() {
        return joinPairs.size();
    }
}

// =============================================================================
// Generalized Skyband - with k-skyband pruning
// =============================================================================
class GenSkyband implements Skyband {
    private TreeSet<SetPair> skyband = new TreeSet<>();
    private TreeMap<EndTimeKey, SetPair> skybandByEndtime = new TreeMap<>();
    private TreeSet<StaircaseItem> kStaircase = new TreeSet<>();
    private Statistics statistics;
    private int k;

    static class EndTimeKey implements Comparable<EndTimeKey> {
        double endTime;
        int id1, id2;

        EndTimeKey(SetPair p) {
            this.endTime = p.getEndTime();
            this.id1 = p.getSet1Id();
            this.id2 = p.getSet2Id();
        }

        public int compareTo(EndTimeKey o) {
            if (endTime != o.endTime) return Double.compare(endTime, o.endTime);
            if (id1 != o.id1) return Integer.compare(id1, o.id1);
            return Integer.compare(id2, o.id2);
        }
    }

    static class StaircaseItem implements Comparable<StaircaseItem> {
        double similarity, endTime;
        StaircaseItem(double sim, double end) {
            similarity = sim;
            endTime = end;
        }
        public int compareTo(StaircaseItem o) {
            return Double.compare(endTime, o.endTime);
        }
    }

    public GenSkyband(int k, Statistics statistics) {
        this.k = k;
        this.statistics = statistics;
    }

    public void update(List<SetPair> candidates) {
        statistics.addStockAdd(candidates.size());

        // Priority queue ordered by reverse endtime
        PriorityQueue<SetPair> heap = new PriorityQueue<>(
                Comparator.comparingDouble(SetPair::getEndTime).reversed()
        );

        TreeSet<SetPair> candidates2 = new TreeSet<>(skyband);
        candidates2.addAll(candidates);
        skyband.clear();
        skybandByEndtime.clear();
        kStaircase.clear();

        for (SetPair cand : candidates2) {
            if (heap.size() < k) {
                skyband.add(cand);
                skybandByEndtime.put(new EndTimeKey(cand), cand);
                heap.offer(cand);
                if (heap.size() == k) {
                    kStaircase.add(new StaircaseItem(cand.getSimilarity(), heap.peek().getEndTime()));
                }
            } else {
                if (cand.getEndTime() <= heap.peek().getEndTime()) {
                    continue;
                } else {
                    skyband.add(cand);
                    skybandByEndtime.put(new EndTimeKey(cand), cand);
                    heap.offer(cand);
                    heap.poll();
                    kStaircase.add(new StaircaseItem(cand.getSimilarity(), heap.peek().getEndTime()));
                }
            }
        }
        statistics.recordStockSize(skyband.size());
    }

    public double threshold(double endTime) {
        StaircaseItem search = new StaircaseItem(0, endTime);
        StaircaseItem found = kStaircase.ceiling(search);
        return found != null ? found.similarity : 0.0;
    }

    public void purge(double currentTime) {
        Iterator<Map.Entry<EndTimeKey, SetPair>> it = skybandByEndtime.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<EndTimeKey, SetPair> entry = it.next();
            if (entry.getKey().endTime <= currentTime) {
                skyband.remove(entry.getValue());
                it.remove();
            } else {
                break;
            }
        }
        kStaircase.removeIf(item -> item.endTime <= currentTime);
    }

    public List<SetPair> getTopK(int k) {
        List<SetPair> result = new ArrayList<>();
        int i = 0;
        for (SetPair p : skyband) {
            if (i++ >= k) break;
            result.add(p);
        }
        return result;
    }

    public void removePairsInvolving(int id) {
        skyband.removeIf(p -> p.involves(id));
        skybandByEndtime.entrySet().removeIf(e -> e.getValue().involves(id));
    }

    public int size() {
        return skyband.size();
    }
}

// =============================================================================
// Optimized Skyband - efficient pruning with dual index
// =============================================================================
class OptSkyband implements Skyband {
    private TreeSet<SetPair> stockBySim = new TreeSet<>();
    private TreeMap<EndTimeKey, SetPair> stockByEndtime = new TreeMap<>();
    private Statistics statistics;
    private int k;

    static class EndTimeKey implements Comparable<EndTimeKey> {
        double endTime, sim;
        int id1, id2;

        EndTimeKey(SetPair p) {
            this(p.getEndTime(), p.getSimilarity(),
                    Math.max(p.getSet1Id(), p.getSet2Id()),
                    Math.min(p.getSet1Id(), p.getSet2Id()));
        }

        EndTimeKey(double e, double s, int i1, int i2) {
            endTime = e; sim = s; id1 = i1; id2 = i2;
        }

        public int compareTo(EndTimeKey o) {
            if (endTime != o.endTime) return Double.compare(endTime, o.endTime);
            if (sim != o.sim) return Double.compare(sim, o.sim);
            if (id1 != o.id1) return Integer.compare(o.id1, id1);
            return Integer.compare(o.id2, id2);
        }
    }

    public OptSkyband(int k, Statistics statistics) {
        this.k = k;
        this.statistics = statistics;
    }



    // Add this to Skyband.java - Replace the entire OptSkyband.update() method

    public void update(List<SetPair> candidates) {
        if (candidates.isEmpty()) return;

        statistics.addStockAdd(candidates.size());

        // Sort candidates by descending similarity (Algorithm 5, line Input)
        candidates.sort(Comparator.comparingDouble(SetPair::getSimilarity).reversed());

        // Special case: stock has less than k elements (lines 2-9)
        int i = 0; // candidate index
        while (stockBySim.size() < k && i < candidates.size()) {
            SetPair c = candidates.get(i);
            stockBySim.add(c);
            stockByEndtime.put(new EndTimeKey(c), c);
            i++;
        }

        if (i >= candidates.size()) {
            statistics.recordStockSize(stockBySim.size());
            return; // All candidates inserted
        }

        // Initialize (lines 10-19)
        double maxSim = candidates.get(0).getSimilarity();
        double maxEnd = candidates.stream()
                .mapToDouble(SetPair::getEndTime)
                .max()
                .orElse(0.0);

        List<SetPair> stockList = new ArrayList<>(stockBySim);
        List<EndTimeKey> endList = new ArrayList<>(stockByEndtime.keySet());

        // Find position s in stock where first candidate would be inserted
        int s = 0;
        for (SetPair p : stockList) {
            if (p.getSimilarity() < maxSim) break;
            s++;
        }

        // Initialize e and t_bound (lines 12-19)
        int e;
        double tBound;
        if (s < k) {
            e = 0;
            s = k;
            tBound = 0.0; // t_J (join time) - we use 0 as relative time
        } else {
            e = s - k;
            tBound = (e > 0) ? endList.get(e - 1).endTime : 0.0;
        }

        // Main merge-insert loop (lines 20-32)
        while (s < stockList.size() && e < endList.size() &&
                endList.get(e).endTime <= maxEnd) {

            // Inner loop: insert relevant candidates (lines 21-25)
            while (i < candidates.size() &&
                    candidates.get(i).getSimilarity() > stockList.get(s).getSimilarity()) {

                SetPair c = candidates.get(i);

                // Check if candidate is relevant (line 22)
                if (c.getEndTime() > tBound) {
                    // Insert into both indexes (lines 23-24)
                    stockBySim.add(c);
                    stockByEndtime.put(new EndTimeKey(c), c);

                    // Update lists for next iteration
                    stockList = new ArrayList<>(stockBySim);
                    endList = new ArrayList<>(stockByEndtime.keySet());
                }
                i++; // line 25
            }

            // Check if stock pair is dominated (line 26)
            SetPair stockPair = stockList.get(s);
            SetPair endPair = stockByEndtime.get(endList.get(e));

            // Compare using stock order: descending sim, descending endTime, descending ids
            boolean stockPairDominatesEndPair =
                    stockPair.getSimilarity() > endPair.getSimilarity() ||
                            (stockPair.getSimilarity() == endPair.getSimilarity() &&
                                    stockPair.getEndTime() < endPair.getEndTime());

            if (stockPairDominatesEndPair) {
                // endPair is irrelevant, remove it (lines 27-28)
                stockBySim.remove(endPair);
                stockByEndtime.remove(endList.get(e));

                // Update lists
                stockList = new ArrayList<>(stockBySim);
                endList = new ArrayList<>(stockByEndtime.keySet());
            } else {
                // endPair is relevant, proceed (lines 29-32)
                tBound = endList.get(e).endTime;
                s++;
                e++;
            }
        }

        // Insert remaining candidates (lines 33-38)
        while (i < candidates.size()) {
            SetPair c = candidates.get(i);

            // Check relevance against last step of skyband (line 34)
            double lastStepEndTime = (e > 0) ? endList.get(e - 1).endTime : 0.0;

            if (c.getEndTime() > lastStepEndTime) {
                stockBySim.add(c);
                stockByEndtime.put(new EndTimeKey(c), c);
                e++; // Adjust index for next iteration
            }
            i++;
        }

        statistics.recordStockSize(stockBySim.size());
    }

    public double threshold(double endTime) {
        EndTimeKey search = new EndTimeKey(endTime, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
        Map.Entry<EndTimeKey, SetPair> found = stockByEndtime.ceilingEntry(search);

        if (found == null) return 0.0;

        int v = stockByEndtime.headMap(found.getKey(), false).size() + 1;
        List<SetPair> stockList = new ArrayList<>(stockBySim);
        int kthIdx = v + k - 1;

        return kthIdx < stockList.size() ? stockList.get(kthIdx).getSimilarity() : 0.0;
    }

    public void purge(double currentTime) {
        EndTimeKey purgeKey = new EndTimeKey(currentTime, Double.MAX_VALUE, 0, 0);
        Map<EndTimeKey, SetPair> toRemove = stockByEndtime.headMap(purgeKey, true);

        for (SetPair p : new ArrayList<>(toRemove.values())) {
            stockBySim.remove(p);
        }
        toRemove.clear();
    }

    public List<SetPair> getTopK(int k) {
        List<SetPair> result = new ArrayList<>();
        int i = 0;
        for (SetPair p : stockBySim) {
            if (i++ >= k) break;
            result.add(p);
        }
        return result;
    }

    public void removePairsInvolving(int id) {
        stockBySim.removeIf(p -> p.involves(id));
        stockByEndtime.entrySet().removeIf(e -> e.getValue().involves(id));
    }

    public int size() {
        return stockBySim.size();
    }
}