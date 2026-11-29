
/**
 * Adapts HTTP requests from the mobile worker to Coordinator operations.
 *
 * <p>Planned responsibility: translate mobile API calls into the same registration, chunk, and
 * result operations used by TCP workers, so the phone is treated as a normal worker without
 * duplicating task-management logic.</p>
 *
 * <p>TODO: implement the adapter in a later phase.</p>
 */
