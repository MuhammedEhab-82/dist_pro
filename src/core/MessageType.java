package core;

/**
 * Identifiers for the logical messages used by the distributed system.
 *
 * <p>Planned values: REGISTER, REGISTERED, CHUNK, RESULT, HEARTBEAT, ABORT, COMPLETED,
 * and ERROR. These names are documented in the project README.</p>
 *
 * <p>TODO: implement as an enum in a later phase. No values are defined yet.</p>
 */

public enum MessageType {
    REGISTER,
    REGISTERED,
    CHUNK,
    RESULT,
    HEARTBEAT,
    ABORT,
    COMPLETED,
    ERROR
}