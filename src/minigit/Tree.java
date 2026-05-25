package minigit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/**
 * Represents a Tree object in the Mini-Git object model.
 *
 * In the Merkle tree structure, a Tree is an internal node that represents
 * a directory snapshot. It maps file paths to their blob hashes:
 *
 *   Tree (hash: abc123...)
 *     ├── "src/Main.java"  → blob def456...
 *     ├── "README.md"      → blob 789abc...
 *     └── "lib/Utils.java" → blob cde012...
 *
 * The tree's own hash is computed from its serialized content (the sorted
 * list of path→hash entries). This means:
 *   - Any change to ANY file produces a new tree hash
 *   - Identical directory states produce identical tree hashes
 *   - This property cascades up to the commit, forming the Merkle tree
 *
 * Storage format (one entry per line, sorted by path):
 *   blob <sha1-hash> <file-path>
 */
public class Tree {

    /** Sorted map of file paths to their blob hashes. TreeMap ensures deterministic ordering. */
    private final TreeMap<String, String> entries;

    private String hash;

    public Tree() {
        this.entries = new TreeMap<>();
    }

    /**
     * Adds a file entry to this tree.
     * @param filePath relative file path (e.g., "src/Main.java")
     * @param blobHash the SHA-1 hash of the file's blob
     */
    public void addEntry(String filePath, String blobHash) {
        entries.put(filePath, blobHash);
    }

    /**
     * Serializes the tree to its canonical string format.
     * Entries are sorted alphabetically by path (guaranteed by TreeMap)
     * to ensure deterministic hashing.
     *
     * @return the serialized tree content
     */
    public String serialize() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            sb.append("blob ").append(entry.getValue()).append(" ").append(entry.getKey()).append("\n");
        }
        return sb.toString();
    }

    /**
     * Computes and caches the SHA-1 hash of the serialized tree content.
     * This hash uniquely identifies this exact directory snapshot.
     *
     * @return the tree's SHA-1 hash
     */
    public String computeHash() {
        if (hash == null) {
            hash = HashUtil.sha1(serialize());
        }
        return hash;
    }

    /**
     * Stores this tree object in the object database.
     * The tree's serialized content is written to .minigit/objects/<tree-hash>.
     *
     * @param objectsDir path to .minigit/objects/
     * @throws IOException if the file cannot be written
     */
    public void store(Path objectsDir) throws IOException {
        String treeHash = computeHash();
        Path target = objectsDir.resolve(treeHash);
        if (!Files.exists(target)) {
            Files.write(target, serialize().getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Returns an unmodifiable view of the tree entries.
     * @return map of filePath → blobHash
     */
    public Map<String, String> getEntries() {
        return java.util.Collections.unmodifiableMap(entries);
    }

    /**
     * Parses a Tree object from its serialized string representation.
     * Used when reading tree objects from the object database (e.g., for 'status' and 'log').
     *
     * @param content the serialized tree content
     * @return a reconstructed Tree object
     */
    public static Tree deserialize(String content) {
        Tree tree = new Tree();
        if (content == null || content.isBlank()) {
            return tree;
        }
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (line.isBlank()) continue;
            // Format: "blob <hash> <path>"
            String[] parts = line.split(" ", 3);
            if (parts.length == 3 && parts[0].equals("blob")) {
                tree.addEntry(parts[2], parts[1]);
            }
        }
        return tree;
    }

    @Override
    public String toString() {
        return "tree " + computeHash() + " (" + entries.size() + " entries)";
    }
}
