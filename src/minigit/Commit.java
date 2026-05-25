package minigit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Represents a Commit object in the Mini-Git object model.
 *
 * A Commit is the root of the Merkle tree for a given snapshot. It contains:
 *   - tree:    SHA-1 hash of the Tree object (directory snapshot)
 *   - parent:  SHA-1 hash of the previous commit (null for initial commit)
 *   - date:    ISO-8601 timestamp of when the commit was created
 *   - message: human-readable description of the changes
 *
 * The Merkle tree integrity guarantee:
 *   Commit (hash: aaa...) → Tree (hash: bbb...) → Blob (hash: ccc...)
 *   If ANY file changes, the blob hash changes, which changes the tree hash,
 *   which changes the commit hash — making tampering detectable.
 *
 * Storage format (one field per line):
 *   tree <tree-hash>
 *   parent <parent-hash|none>
 *   date <ISO-8601 timestamp>
 *   message <commit message>
 */
public class Commit {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
                    .withZone(ZoneId.systemDefault());

    private final String treeHash;
    private final String parentHash; // null for the initial commit
    private final String date;
    private final String message;
    private String hash;

    /**
     * Creates a new commit.
     * @param treeHash   SHA-1 hash of the associated Tree object
     * @param parentHash SHA-1 hash of the parent commit, or null if initial
     * @param message    commit message describing the changes
     */
    public Commit(String treeHash, String parentHash, String message) {
        this.treeHash = treeHash;
        this.parentHash = parentHash;
        this.date = FORMATTER.format(Instant.now());
        this.message = message;
    }

    // Private constructor for deserialization (preserves original date)
    private Commit(String treeHash, String parentHash, String date, String message) {
        this.treeHash = treeHash;
        this.parentHash = parentHash;
        this.date = date;
        this.message = message;
    }

    /**
     * Serializes the commit to its canonical storage format.
     * The deterministic format ensures identical commits produce identical hashes.
     */
    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append("tree ").append(treeHash).append("\n");
        sb.append("parent ").append(parentHash != null ? parentHash : "none").append("\n");
        sb.append("date ").append(date).append("\n");
        sb.append("message ").append(message).append("\n");
        return sb.toString();
    }

    /**
     * Computes the SHA-1 hash of this commit's serialized content.
     * @return the commit's unique identifier
     */
    public String computeHash() {
        if (hash == null) {
            hash = HashUtil.sha1(serialize());
        }
        return hash;
    }

    /**
     * Stores this commit object in the object database.
     * @param objectsDir path to .minigit/objects/
     * @throws IOException if the file cannot be written
     */
    public void store(Path objectsDir) throws IOException {
        String commitHash = computeHash();
        Path target = objectsDir.resolve(commitHash);
        Files.write(target, serialize().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Parses a Commit object from its serialized string representation.
     * Used when traversing commit history (the 'log' command).
     *
     * @param content the serialized commit content
     * @return a reconstructed Commit object
     */
    public static Commit deserialize(String content) {
        String treeHash = null;
        String parentHash = null;
        String date = null;
        String message = null;

        String[] lines = content.split("\n");
        for (String line : lines) {
            if (line.startsWith("tree ")) {
                treeHash = line.substring(5);
            } else if (line.startsWith("parent ")) {
                String val = line.substring(7);
                parentHash = val.equals("none") ? null : val;
            } else if (line.startsWith("date ")) {
                date = line.substring(5);
            } else if (line.startsWith("message ")) {
                message = line.substring(8);
            }
        }

        Commit commit = new Commit(treeHash, parentHash, date, message);
        // Pre-compute hash from the stored content to ensure consistency
        commit.hash = HashUtil.sha1(content);
        return commit;
    }

    // --- Getters ---

    public String getTreeHash() {
        return treeHash;
    }

    public String getParentHash() {
        return parentHash;
    }

    public String getDate() {
        return date;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "commit " + computeHash() + " | " + date + " | " + message;
    }
}
