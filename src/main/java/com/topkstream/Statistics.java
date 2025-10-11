package com.topkstream;

public class Statistics {
    private long universeSize;
    private long lookups;
    private long preCandidates;
    private long candidates;
    private long invListDelete;
    private long stockAdd;
    private long stockSizeSum;
    private long stockSizeCount;
    private long stockSizeMax;
    private long windowSizeSum;
    private long windowSizeCount;

    public void incrementUniverseSize() { universeSize++; }
    public void incrementLookups() { lookups++; }
    public void incrementPreCandidates() { preCandidates++; }
    public void incrementCandidates() { candidates++; }
    public void incrementInvListDelete() { invListDelete++; }
    public void addStockAdd(int count) { stockAdd += count; }

    public void recordStockSize(int size) {
        stockSizeSum += size;
        stockSizeCount++;
        stockSizeMax = Math.max(stockSizeMax, size);
    }

    public void recordWindowSize(int size) {
        windowSizeSum += size;
        windowSizeCount++;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("Statistics:\n");
        if (universeSize > 0) sb.append(String.format("%20s %14d\n", "universeSize", universeSize));
        if (lookups > 0) sb.append(String.format("%20s %14d\n", "lookups", lookups));
        if (preCandidates > 0) sb.append(String.format("%20s %14d\n", "preCandidates", preCandidates));
        if (candidates > 0) sb.append(String.format("%20s %14d\n", "candidates", candidates));
        if (stockSizeCount > 0) {
            sb.append(String.format("%20s %14d\n", "stocksize avg", stockSizeSum / stockSizeCount));
            sb.append(String.format("%20s %14d\n", "stocksize max", stockSizeMax));
        }
        if (windowSizeCount > 0) {
            sb.append(String.format("%20s %14d\n", "windowsize avg", windowSizeSum / windowSizeCount));
        }
        if (invListDelete > 0) sb.append(String.format("%20s %14d\n", "invlistdelete", invListDelete));
        if (stockAdd > 0) sb.append(String.format("%20s %14d\n", "stockadd", stockAdd));
        return sb.toString();
    }
}