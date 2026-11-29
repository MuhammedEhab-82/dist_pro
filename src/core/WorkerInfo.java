package core;

/**
 * Coordinator-side information about a connected worker.
 *
 * <p>Planned fields: worker ID, display name or address, connection type (TCP or HTTP),
 * status, last heartbeat time, current chunk, and completed work count.</p>
 *
 * <p>TODO: define the model in a later phase.</p>
 */

public class WorkerInfo {

    private String id;
    private String address;
    private boolean connected;
    private long lastHeartbeat;

    public WorkerInfo() {
    }

    public WorkerInfo(String id, String address) {
        this.id = id;
        this.address = address;
        this.connected = true;
        this.lastHeartbeat = System.currentTimeMillis();
    }

    public void updateHeartbeat() {
        this.lastHeartbeat = System.currentTimeMillis();
    }

    public String getId() {
        return id;
    }

    public String getAddress() {
        return address;
    }

    public boolean isConnected() {
        return connected;
    }

    public long getLastHeartbeat() {
        return lastHeartbeat;
    }

    public void setConnected(boolean connected) {
        this.connected = connected;
    }
}