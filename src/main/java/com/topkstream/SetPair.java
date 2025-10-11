package com.topkstream;

public class SetPair implements Comparable<SetPair> {
    private final int set1Id;
    private final int set2Id;
    private final double similarity;
    private final double endTime;

    public SetPair(int id1, int id2, double similarity, double endTime) {
        this.set1Id = Math.max(id1, id2);
        this.set2Id = Math.min(id1, id2);
        this.similarity = similarity;
        this.endTime = endTime;
    }

    public int getSet1Id() { return set1Id; }
    public int getSet2Id() { return set2Id; }
    public double getSimilarity() { return similarity; }
    public double getEndTime() { return endTime; }
    public boolean involves(int id) { return set1Id == id || set2Id == id; }

    @Override
    public int compareTo(SetPair o) {
        if (similarity != o.similarity) return Double.compare(o.similarity, similarity);
        if (endTime != o.endTime) return Double.compare(o.endTime, endTime);
        if (set1Id != o.set1Id) return Integer.compare(set1Id, o.set1Id);
        return Integer.compare(set2Id, o.set2Id);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof SetPair)) return false;
        SetPair p = (SetPair) o;
        return set1Id == p.set1Id && set2Id == p.set2Id;
    }

    @Override
    public int hashCode() { return 31 * set1Id + set2Id; }

    @Override
    public String toString() {
        return set1Id + " " + set2Id + " " + similarity + " " + endTime;
    }
}