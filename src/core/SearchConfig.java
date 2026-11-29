package core;

/**
 * Search parameters supplied to the Coordinator.
 *
 * <p>Planned fields: target SHA-256 hash, character set, password length, total search space,
 * and chunk size.</p>
 *
 * <p>TODO: define the model and validation rules in a later phase.</p>
 */

public class SearchConfig {

    private final String targetHash;
    private final String charset;
    private final int passwordLength;

    public SearchConfig(
            String targetHash,
            String charset,
            int passwordLength
    ) {
        this.targetHash = targetHash;
        this.charset = charset;
        this.passwordLength = passwordLength;
    }

    public String getTargetHash() {
        return targetHash;
    }

    public String getCharset() {
        return charset;
    }

    public int getPasswordLength() {
        return passwordLength;
    }
}