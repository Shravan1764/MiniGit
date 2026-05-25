package minigit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * Represents the staging area (Index) for Mini-Git.
 *
 * The Index acts as an intermediate layer between the working directory
 * and the repository's commit history:
 *
 *   Working Directory  →  Index (staging area)  →  Commit
 *       (add)                                       (commit)
 *
 * When a user runs 'add <file>', the file's path and blob hash are recorded
 * in the index. When 'commit' is run, all staged entries are bundled into
 * a Tree object, which is then referenced by the new Commit.
 *
 * Storage format (.minigit/index): one entry per line
 *   <file-path> <blob-hash>
 *
 * Entries are kept sorted by file path for deterministic behavior.
 */
public class Index {

    /** Sorted map: relative file path → blob SHA-1 hash */
    private final TreeMap<String, String> stagedFiles;
    private final Path indexPath;

    /**
     * Creates an Index bound to the given index file path.
     * @param indexPath path to .minigit/index
     */
    public Index(Path indexPath) {
        this.indexPath = indexPath;
        this.stagedFiles = new TreeMap<>();
    }

    /**
     * Loads the index from disk.
     * Parses each line of the index file into path→hash entries.
     *
     * @throws IOException if the index file cannot be read
     */
    public void load() throws IOException {
        stagedFiles.clear();
        if (Files.exists(indexPath)) {
            String content = Files.readString(indexPath, StandardCharsets.UTF_8);
            if (!content.isBlank()) {
                String[] lines = content.split("\n");
                for (String line : lines) {
                    if (line.isBlank()) continue;
                    // Format: "<path> <hash>"
                    int lastSpace = line.lastIndexOf(' ');
                    if (lastSpace > 0) {
                        String filePath = line.substring(0, lastSpace);
                        String hash = line.substring(lastSpace + 1);
                        stagedFiles.put(filePath, hash);
                    }
                }
            }
        }
    }

    /**
     * Persists the current staged entries to the index file.
     * @throws IOException if the index file cannot be written
     */
    public void save() throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : stagedFiles.entrySet()) {
            sb.append(entry.getKey()).append(" ").append(entry.getValue()).append("\n");
        }
        Files.writeString(indexPath, sb.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Stages a file by recording its path and blob hash.
     * If the file was previously staged, its hash is updated.
     *
     * @param filePath relative file path
     * @param blobHash SHA-1 hash of the file's current contents
     */
    public void add(String filePath, String blobHash) {
        stagedFiles.put(filePath, blobHash);
    }

    /**
     * Clears all staged entries (called after a successful commit).
     * @throws IOException if the index file cannot be written
     */
    public void clear() throws IOException {
        stagedFiles.clear();
        save();
    }

    /**
     * Returns an unmodifiable view of all staged entries.
     * @return map of filePath → blobHash
     */
    public Map<String, String> getEntries() {
        return Collections.unmodifiableMap(stagedFiles);
    }

    /**
     * Checks if the staging area is empty.
     * @return true if no files are staged
     */
    public boolean isEmpty() {
        return stagedFiles.isEmpty();
    }

    /**
     * Returns the number of staged files.
     * @return count of staged entries
     */
    public int size() {
        return stagedFiles.size();
    }
}
