package com.topkstream;

import java.util.*;

public class TopKStreamStatic extends Algorithm {
    private final List<AlgoRecord> batch = new ArrayList<>();
    private final long batchSize;
    private final TopKReporter reporter;
    private int nextRecordId = 0;

    static class AlgoRecord {
        Record record;
        int recordId;
        AlgoRecord(Record r, int id) {
            record = r;
            recordId = id;
        }
    }

    public TopKStreamStatic(int k, double windowSize, TopKReporter reporter,
                            long batchSize, String perSetTimeFile) {
        super(k, windowSize, perSetTimeFile);
        this.batchSize = batchSize;
        this.reporter = reporter;
    }

    @Override
    public void addRecord(Record record) {
        batch.add(new AlgoRecord(record, nextRecordId++));
        if (batch.size() >= batchSize) {
            processBatch();
            batch.clear();
        }
    }

    @Override
    public void contJoin() {
        if (!batch.isEmpty()) {
            processBatch();
            batch.clear();
        }
    }

    private void processBatch() {
        perSetTimingStart();

        batch.sort(Comparator.comparingDouble(ar -> ar.record.getStartTime()));

        // Sort by size
        List<AlgoRecord> recordPointers = new ArrayList<>(batch);
        recordPointers.sort(Comparator.comparingInt(ar -> ar.record.getTokens().size()));

        TreeSet<SetPair> results = new TreeSet<>();
        Map<Long, List<InvListItem>> invList = new HashMap<>();

        // Event queue
        PriorityQueue<StaticEvent> eventQueue = new PriorityQueue<>();
        Set<Pair> dedupKeeper = new HashSet<>();

        // Schedule initial events
        int curLen = recordPointers.get(0).record.getTokens().size();
        int lenRangeBegin = 0;

        for (int i = 0; i < recordPointers.size(); i++) {
            AlgoRecord ar = recordPointers.get(i);
            if (ar.record.getTokens().size() != curLen) {
                int lenRangeEnd = i;
                double ub = Similarity.upperBoundProbe(curLen, 0);
                eventQueue.offer(new StaticEvent(lenRangeBegin, lenRangeEnd, 0, curLen, ub));
                curLen = ar.record.getTokens().size();
                lenRangeBegin = lenRangeEnd;
            }
        }
        // Last range
        double ub = Similarity.upperBoundProbe(curLen, 0);
        eventQueue.offer(new StaticEvent(lenRangeBegin, recordPointers.size(), 0, curLen, ub));

        double thres = 0.0;
        boolean doIndexInsertion = true;

        while (!eventQueue.isEmpty()) {
            StaticEvent event = eventQueue.poll();
            int recLen = event.recLen;

            if (results.size() == k && results.last().getSimilarity() >= event.threshold) {
                break;
            }

            for (int s = event.recordIdBegin; s < event.recordIdEnd; s++) {
                AlgoRecord record = recordPointers.get(s);
                long token = record.record.getTokens().get(event.position);

                List<InvListItem> invListItems = invList.getOrDefault(token, new ArrayList<>());
                statistics.incrementLookups();

                for (InvListItem item : invListItems) {
                    statistics.incrementPreCandidates();
                    AlgoRecord indexedRecord = recordPointers.get(item.recordId);
                    int indRecLen = indexedRecord.record.getTokens().size();
                    int indPos = item.position;

                    // Length filter
                    if (indRecLen < Similarity.minOverlap(indRecLen, recLen, thres) ||
                            indRecLen > recLen / thres) {
                        continue;
                    }

                    Pair testPair = new Pair(s, item.recordId);
                    if (!dedupKeeper.contains(testPair)) {
                        statistics.incrementCandidates();

                        int minO = Similarity.minOverlap(recLen, indRecLen, thres);
                        int overlap = Similarity.computeOverlap(
                                record.record.getTokens(),
                                indexedRecord.record.getTokens(),
                                event.position + 1, indPos + 1, 1);

                        double simVal = Similarity.jaccard(
                                record.record.getTokens(),
                                indexedRecord.record.getTokens());

                        if (overlap >= minO) {
                            dedupKeeper.add(testPair);
                        }

                        results.add(new SetPair(
                                record.recordId,
                                indexedRecord.recordId,
                                simVal,
                                indexedRecord.record.getStartTime() + windowSize));

                        if (results.size() > k) {
                            results.pollLast();
                        }
                        if (results.size() == k) {
                            thres = results.last().getSimilarity();
                        }
                    }
                }

                if (doIndexInsertion) {
                    double upperBoundIndex = Similarity.upperBoundProbe(recLen, event.position);
                    if (upperBoundIndex > thres) {
                        invList.computeIfAbsent(token, t -> new ArrayList<>())
                                .add(new InvListItem(s, event.position));
                    } else {
                        doIndexInsertion = false;
                    }
                }
            }

            if (event.position + 1 < recLen) {
                double upperBound = Similarity.upperBoundProbe(recLen, event.position + 1);
                eventQueue.offer(new StaticEvent(
                        event.recordIdBegin, event.recordIdEnd,
                        event.position + 1, recLen, upperBound));
            }
        }

        reporter.report(new ArrayList<>(results), batch.size() - 1);
        perSetTimingStop();
    }

    static class InvListItem {
        int recordId;
        int position;
        InvListItem(int id, int pos) {
            recordId = id;
            position = pos;
        }
    }

    static class StaticEvent implements Comparable<StaticEvent> {
        int recordIdBegin;
        int recordIdEnd;
        int position;
        int recLen;
        double threshold;

        StaticEvent(int begin, int end, int pos, int len, double thres) {
            recordIdBegin = begin;
            recordIdEnd = end;
            position = pos;
            recLen = len;
            threshold = thres;
        }

        public int compareTo(StaticEvent o) {
            if (threshold != o.threshold) {
                return Double.compare(threshold, o.threshold);
            }
            return Integer.compare(o.recLen, recLen);
        }
    }

    static class Pair {
        int first, second;
        Pair(int a, int b) {
            first = Math.max(a, b);
            second = Math.min(a, b);
        }
        public boolean equals(Object o) {
            if (!(o instanceof Pair)) return false;
            Pair p = (Pair) o;
            return first == p.first && second == p.second;
        }
        public int hashCode() {
            return 31 * first + second;
        }
    }
}