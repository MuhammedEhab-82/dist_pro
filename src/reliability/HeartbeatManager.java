
/**
 * Heartbeat tracking and worker failure detection.
 *
 * <p>Planned responsibilities: record heartbeats, detect timed-out or disconnected workers,
 * notify the Coordinator about failures and their unfinished chunks, and support global
 * cancellation. Reassignment decisions remain with the Coordinator.</p>
 *
 * <p>There is intentionally no separate WorkerMonitor class.</p>
 *
 * <p>TODO: implement heartbeat monitoring in a later phase.</p>
 */
