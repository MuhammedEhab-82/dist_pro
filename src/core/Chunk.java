package core;

public class Chunk {

    private int id;
    private long startIndex;
    private long endIndex;

    public Chunk() {
    }

    public Chunk(int id, long startIndex, long endIndex) {
        this.id = id;
        this.startIndex = startIndex;
        this.endIndex = endIndex;
    }

    public int getId() {
        return id;
    }

    public long getStartIndex() {
        return startIndex;
    }

    public long getEndIndex() {
        return endIndex;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setStartIndex(long startIndex) {
        this.startIndex = startIndex;
    }

    public void setEndIndex(long endIndex) {
        this.endIndex = endIndex;
    }
}