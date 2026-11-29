
/**
 * Local SHA-256 brute-force engine.
 *
 * <p>Planned responsibilities: generate candidate strings for a chunk, compute their SHA-256
 * hashes, compare them with the target, and use a thread pool sized to the available CPU
 * cores. Reports progress and matches to the worker layer.</p>
 *
 * <p>TODO: implement candidate generation and hashing in a later phase.</p>
 */
