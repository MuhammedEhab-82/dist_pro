package core;

/**
 * Shared message envelope exchanged between the Coordinator and workers.
 *
 * <p>Planned fields: message type, worker ID, chunk ID, payload, and status. The final field
 * list must be agreed by the team before the TCP and HTTP layers are implemented.</p>
 *
 * <p>TODO: define the message model in a later phase. No serialization is implemented yet.</p>
 */

public class Message {

    private MessageType type;
    private String workerId;
    private Chunk chunk;
    private String result;
    private String message;

    public Message() {
    }

    public Message(MessageType type) {
        this.type = type;
    }

    public MessageType getType() {
        return type;
    }

    public void setType(MessageType type) {
        this.type = type;
    }

    public String getWorkerId() {
        return workerId;
    }

    public void setWorkerId(String workerId) {
        this.workerId = workerId;
    }

    public Chunk getChunk() {
        return chunk;
    }

    public void setChunk(Chunk chunk) {
        this.chunk = chunk;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
