package minigit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Represents a Blob object in the Mini-Git object model.
 *
 * In Git's Merkle tree structure, a Blob is a leaf node that stores the
 * raw contents of a single file. The blob is identified by the SHA-1 hash
 * of its contents, enabling content-addressable storage:
 *   - Identical files share the same blob (deduplication)
 *   - Any change to file content produces a completely different hash
 *
 * Storage layout: .minigit/objects/<sha1-hash>
 */
public class Blob {

    private final String hash;
    private final Path sourcePath;

    /**
     * Creates a Blob from a working directory file.
     * @param sourcePath the original file path in the working directory
     * @param hash the SHA-1 hash of the file's contents
     */
    public Blob(Path sourcePath, String hash) {
        this.sourcePath = sourcePath;
        this.hash = hash;
    }

    /**
     * Stores this blob's content in the object database.
     * Copies the file into .minigit/objects/ using its SHA-1 hash as the filename.
     * If the object already exists (same content), the write is skipped (deduplication).
     *
     * @param objectsDir the path to .minigit/objects/
     * @throws IOException if the file cannot be copied
     */
    public void store(Path objectsDir) throws IOException {
        Path target = objectsDir.resolve(hash);
        if (!Files.exists(target)) {
            Files.copy(sourcePath, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public String getHash() {
        return hash;
    }

    public Path getSourcePath() {
        return sourcePath;
    }

    @Override
    public String toString() {
        return "blob " + hash + " " + sourcePath;
    }
}
