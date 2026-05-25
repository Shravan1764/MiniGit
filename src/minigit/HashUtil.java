package minigit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Utility class for computing SHA-1 hashes.
 * SHA-1 produces a 40-character hexadecimal digest, used as unique identifiers
 * for all objects (blobs, trees, commits) in our version control system —
 * forming the basis of our content-addressable storage and Merkle tree structure.
 */
public final class HashUtil {

    private HashUtil() {
        // Prevent instantiation — pure utility class
    }

    /**
     * Computes the SHA-1 hash of raw byte data.
     * @param data the byte array to hash
     * @return 40-character lowercase hex string
     */
    public static String sha1(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(data);
            return bytesToHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-1 is guaranteed by every JVM, so this should never happen
            throw new RuntimeException("SHA-1 algorithm not available", e);
        }
    }

    /**
     * Computes the SHA-1 hash of a string (using UTF-8 encoding).
     * Used for hashing tree and commit object content.
     * @param content the string to hash
     * @return 40-character lowercase hex string
     */
    public static String sha1(String content) {
        return sha1(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * Computes the SHA-1 hash of a file's contents.
     * Used when staging files (the 'add' command).
     * @param filePath path to the file
     * @return 40-character lowercase hex string
     * @throws IOException if the file cannot be read
     */
    public static String sha1File(Path filePath) throws IOException {
        byte[] fileBytes = Files.readAllBytes(filePath);
        return sha1(fileBytes);
    }

    /**
     * Converts a byte array to its lowercase hexadecimal string representation.
     * Each byte maps to exactly 2 hex characters.
     */
    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
