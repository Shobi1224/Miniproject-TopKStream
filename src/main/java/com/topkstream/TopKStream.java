package com.topkstream;

import java.util.*;

public class TopKStream extends Algorithm {
    private final Deque<AlgoRecord> records = new ArrayDeque<>();
    private final Skyband skyband;
    private final Map<Long, Deque<IndexEntry>> candidateIndex = new HashMap<>();
    private final TopKReporter reporter;
    private long removedItems = 0;
    private long nextRecordId = 0;

    // Options
    private final boolean posFilter;
    private final boolean noBatch;
    private final boolean optOrder;
    private final boolean bruteForce;

    static class AlgoRecord {
        Record record;
        int candidateCount = 0;
        double threshold = 0.0;
        int p1 = 0, p2 = 0; // Positional filter fields
        AlgoRecord(Record r) { record = r; }
    }


    static class TokenInfo {
        Long token;
        int listSize;

        TokenInfo(Long token, int listSize) {
            this.token = token;
            this.listSize = listSize;
        }
    }

    static class IndexEntry {
        int setId;
        int position;
        IndexEntry(int id, int pos) { setId = id; position = pos; }
    }

    public TopKStream(int k, double windowSize, TopKReporter reporter,
                      String perSetTimeFile, boolean posFilter, boolean noBatch,
                      boolean optOrder, boolean bruteForce, String skybandType) {
        super(k, windowSize, perSetTimeFile);
        this.reporter = reporter;
        this.posFilter = posFilter;
        this.noBatch = noBatch;
        this.optOrder = optOrder;
        this.bruteForce = bruteForce;

        // Create appropriate skyband
        if (skybandType.equals("base")) {
            this.skyband = new NaiveSkyband(statistics);
        } else if (skybandType.equals("gen")) {
            this.skyband = new GenSkyband(k, statistics);
        } else {
            this.skyband = new OptSkyband(k, statistics);
        }
    }

    @Override
    public void addRecord(Record record) {
        records.addLast(new AlgoRecord(record));
    }

    @Override
    public void contJoin() {
        List<AlgoRecord> recList = new ArrayList<>(records);
        while (nextRecordId < removedItems + recList.size()) {
            int idx = (int)(nextRecordId - removedItems);
            handleRecord((int)nextRecordId, recList.get(idx));
            nextRecordId++;
        }
    }

    private void handleRecord(int recordId, AlgoRecord algoRec) {
        perSetTimingStart();

        Record record = algoRec.record;
        record.setEndTime(record.getStartTime() + windowSize);
        currentTime = record.getStartTime();

        // Phase out expired records
        phaseOut(currentTime);

        // Generate candidates
        List<SetPair> candidates = generateCandidates(recordId, algoRec);

        // Insert to skyband
        if (noBatch) {
            // Insert one by one
            for (SetPair c : candidates) {
                skyband.update(Arrays.asList(c));
            }
        } else {
            // Batch insert
            skyband.update(candidates);
        }

        // Report top-k
        reporter.report(skyband.getTopK(k), recordId);

        statistics.recordWindowSize((int)(nextRecordId - removedItems));

        perSetTimingStop();
    }

    private void phaseOut(double time) {
        skyband.purge(time);

        while (!records.isEmpty() && records.peekFirst().record.getEndTime() <= time) {
            AlgoRecord exp = records.pollFirst();
            removeFromIndex(exp.record, (int)removedItems);
            skyband.removePairsInvolving((int)removedItems);
            removedItems++;
        }
    }

    private void removeFromIndex(Record record, int recId) {
        int recPos = 0;
        for (Long token : record.getTokens()) {
            Deque<IndexEntry> list = candidateIndex.get(token);
            if (list != null) {
                assert !list.isEmpty();
                assert list.peekFirst().setId == recId;
                list.pollFirst();
                if (list.isEmpty()) {
                    candidateIndex.remove(token);
                    statistics.incrementInvListDelete();
                }
            }
            recPos++;
        }
    }



    // Add this method to TopKStream.java

    private List<Long> orderTokensDynamic(Record record) {
        // Create min-heap ordered by list size (shortest lists first)
        PriorityQueue<TokenInfo> heap = new PriorityQueue<>(
                Comparator.comparingInt(t -> t.listSize)
        );

        // Add all tokens with their current list sizes
        for (Long token : record.getTokens()) {
            int listSize = getListSize(token);
            heap.offer(new TokenInfo(token, listSize));
        }

        // Extract in order of increasing list size
        List<Long> ordered = new ArrayList<>();
        while (!heap.isEmpty()) {
            ordered.add(heap.poll().token);
        }

        return ordered;
    }

    private List<SetPair> generateCandidates(int recordId, AlgoRecord algoRec) {
        List<SetPair> cands = new ArrayList<>();
        Record record = algoRec.record;

        if (bruteForce) {
            // Brute force: check all pairs
            int idx = 0;
            for (AlgoRecord ir : records) {
                statistics.incrementPreCandidates();
                int iid = (int)(removedItems + idx++);
                if (iid >= recordId) break;

                double et = Math.min(ir.record.getEndTime(), record.getEndTime());
                double threshold = skyband.threshold(et);

                int overlap = Similarity.computeOverlap(
                        record.getTokens(), ir.record.getTokens(), 0, 0, 0);

                if (overlap > 0) {
                    double sim = Similarity.jaccard(record.getTokens(), ir.record.getTokens());
                    if (sim > threshold) {
                        cands.add(new SetPair(recordId, iid, sim, et));
                    }
                }
            }
        } else {
            // Indexed candidate generation
            List<Long> tokens ;

            if (optOrder) {
                tokens = orderTokensDynamic(record);
            }
            else{
                tokens = new ArrayList<>(record.getTokens());
            }

            List<Integer> candidateList = new ArrayList<>();

            for (int rho = 0; rho < tokens.size(); rho++) {
                Long token = tokens.get(rho);
                statistics.incrementLookups();

                Deque<IndexEntry> list = candidateIndex.getOrDefault(token, new ArrayDeque<>());

                double probingUpperBound = Similarity.upperBoundProbe(record.getTokens().size(), rho + 1);

                Iterator<IndexEntry> it = list.descendingIterator();
                while (it.hasNext()) {
                    IndexEntry head = it.next();
                    statistics.incrementPreCandidates();

                    AlgoRecord ir = getRecordAt((int)(head.setId - removedItems));
                    double et = Math.min(ir.record.getEndTime(), record.getEndTime());

                    // Get threshold
                    if (ir.candidateCount == 0) {
                        ir.threshold = skyband.threshold(et);
                    }

                    if (probingUpperBound < ir.threshold) {
                        break;
                    }

                    // Add to candidate set
                    if (ir.candidateCount == 0) {
                        candidateList.add(head.setId);
                    }
                    ir.candidateCount++;

                    // Positional filter: save positions
                    if (posFilter) {
                        ir.p2 = head.position;
                        ir.p1 = rho;
                    }
                }
            }

            // Verify candidates
            for (int iid : candidateList) {
                AlgoRecord ir = getRecordAt((int)(iid - removedItems));
                double et = Math.min(ir.record.getEndTime(), record.getEndTime());

                int minO = Similarity.minOverlap(
                        record.getTokens().size(),
                        ir.record.getTokens().size(),
                        ir.threshold);

                int overlap;
                if (posFilter) {
                    overlap = Similarity.computeOverlapPosFilter(
                            record.getTokens(), ir.record.getTokens(),
                            minO, ir.p1 + 1, ir.p2 + 1, ir.candidateCount);
                } else {
                    overlap = Similarity.computeOverlap(
                            record.getTokens(), ir.record.getTokens(), 0, 0, 0);
                }

                ir.candidateCount = 0; // Reset for next round

                if (overlap == 0 && posFilter) continue;

                if (overlap >= minO) {
                    double sim = Similarity.jaccard(record.getTokens(), ir.record.getTokens());
                    if (sim > ir.threshold) {
                        cands.add(new SetPair(recordId, iid, sim, et));
                        statistics.incrementCandidates();
                    }
                }
            }

            // Index current record
            List<Long> rtokens = record.getTokens();
            for (int pos = 0; pos < rtokens.size(); pos++) {
                Deque<IndexEntry> list = candidateIndex.computeIfAbsent(
                        rtokens.get(pos), k -> new ArrayDeque<>());
                list.addLast(new IndexEntry(recordId, pos));
            }
        }

        return cands;
    }

    private AlgoRecord getRecordAt(int idx) {
        Iterator<AlgoRecord> it = records.iterator();
        for (int i = 0; i < idx; i++) it.next();
        return it.next();
    }

    private int getListSize(Long token) {
        Deque<IndexEntry> list = candidateIndex.get(token);
        return list != null ? list.size() : 0;
    }
}