package minigit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Core repository class that orchestrates all Mini-Git operations.
 *
 * This class encapsulates the repository structure and provides methods
 * for each CLI command (init, add, commit, log, status).
 *
 * Repository layout:
 *   .minigit/
 *   ├── objects/     # Content-addressable object store (blobs, trees, commits)
 *   ├── refs/
 *   │   └── heads/
 *   │       └── main # Points to the latest commit on the 'main' branch
 *   ├── HEAD         # Points to the current branch (ref: refs/heads/main)
 *   └── index        # The staging area
 */
public class Repository {

    private static final String MINIGIT_DIR = ".minigit";
    private static final String OBJECTS_DIR = "objects";
    private static final String REFS_DIR = "refs";
    private static final String HEADS_DIR = "heads";
    private static final String HEAD_FILE = "HEAD";
    private static final String INDEX_FILE = "index";
    private static final String DEFAULT_BRANCH = "main";

    private final Path rootDir;      // Working directory (project root)
    private final Path minigitDir;   // .minigit/
    private final Path objectsDir;   // .minigit/objects/
    private final Path refsDir;      // .minigit/refs/
    private final Path headsDir;     // .minigit/refs/heads/
    private final Path headFile;     // .minigit/HEAD
    private final Path indexPath;    // .minigit/index

    /**
     * Creates a Repository instance rooted at the given directory.
     * @param rootDir the project root directory
     */
    public Repository(Path rootDir) {
        this.rootDir = rootDir;
        this.minigitDir = rootDir.resolve(MINIGIT_DIR);
        this.objectsDir = minigitDir.resolve(OBJECTS_DIR);
        this.refsDir = minigitDir.resolve(REFS_DIR);
        this.headsDir = refsDir.resolve(HEADS_DIR);
        this.headFile = minigitDir.resolve(HEAD_FILE);
        this.indexPath = minigitDir.resolve(INDEX_FILE);
    }

    // ========================================================================
    // INIT — Initialize a new repository
    // ========================================================================

    /**
     * Initializes a new Mini-Git repository in the current directory.
     *
     * Creates the .minigit directory structure:
     *   .minigit/objects/       → object store
     *   .minigit/refs/heads/    → branch references
     *   .minigit/HEAD           → current branch pointer
     *   .minigit/index          → empty staging area
     *
     * @throws IOException if directory creation fails
     */
    public void init() throws IOException {
        if (Files.exists(minigitDir)) {
            System.out.println("Repository already initialized in " + minigitDir.toAbsolutePath());
            return;
        }

        // Create directory structure
        Files.createDirectories(objectsDir);
        Files.createDirectories(headsDir);

        // HEAD points to the default branch (symbolic reference)
        Files.writeString(headFile, "ref: refs/heads/" + DEFAULT_BRANCH + "\n", StandardCharsets.UTF_8);

        // Create empty index file
        Files.writeString(indexPath, "", StandardCharsets.UTF_8);

        System.out.println("Initialized empty Mini-Git repository in " + minigitDir.toAbsolutePath());
    }

    // ========================================================================
    // ADD — Stage a file
    // ========================================================================

    /**
     * Stages a file for the next commit.
     *
     * Process:
     * 1. Resolve the file path relative to the repository root
     * 2. Compute the SHA-1 hash of the file's contents
     * 3. Store the file as a Blob in .minigit/objects/
     * 4. Update the index with the file path and blob hash
     *
     * @param filePath path to the file to stage (relative or absolute)
     * @throws IOException if the file cannot be read or stored
     */
    public void add(String filePath) throws IOException {
        ensureInitialized();

        Path absPath = rootDir.resolve(filePath).normalize();
        if (!Files.exists(absPath)) {
            System.out.println("Error: File '" + filePath + "' does not exist.");
            return;
        }
        if (Files.isDirectory(absPath)) {
            System.out.println("Error: '" + filePath + "' is a directory. Only files can be added.");
            return;
        }

        // Compute relative path for consistent storage across platforms
        String relativePath = rootDir.relativize(absPath).toString().replace('\\', '/');

        // Step 1: Hash the file contents
        String blobHash = HashUtil.sha1File(absPath);

        // Step 2: Store as a Blob object
        Blob blob = new Blob(absPath, blobHash);
        blob.store(objectsDir);

        // Step 3: Update the index (staging area)
        Index index = new Index(indexPath);
        index.load();
        index.add(relativePath, blobHash);
        index.save();

        System.out.println("Staged: " + relativePath + " [" + blobHash.substring(0, 7) + "]");
    }

    // ========================================================================
    // COMMIT — Create a snapshot
    // ========================================================================

    /**
     * Creates a new commit from the current staging area.
     *
     * Process (Merkle tree construction):
     * 1. Read all staged entries from the index
     * 2. Build a Tree object mapping file paths → blob hashes
     * 3. Compute the Tree's SHA-1 hash and store it
     * 4. Create a Commit object pointing to the Tree + parent commit
     * 5. Store the Commit and update HEAD
     * 6. Clear the staging area
     *
     * Merkle tree formed:
     *   Commit (new hash)
     *     └── Tree (hash of all entries)
     *           ├── Blob (file1 hash)
     *           ├── Blob (file2 hash)
     *           └── Blob (file3 hash)
     *
     * @param message the commit message
     * @throws IOException if objects cannot be written
     */
    public void commit(String message) throws IOException {
        ensureInitialized();

        // Load the staging area
        Index index = new Index(indexPath);
        index.load();

        if (index.isEmpty()) {
            System.out.println("Nothing to commit. Use 'add' to stage files.");
            return;
        }

        // Step 1: Build the Tree object from staged entries
        Tree tree = new Tree();
        for (Map.Entry<String, String> entry : index.getEntries().entrySet()) {
            tree.addEntry(entry.getKey(), entry.getValue());
        }

        // Step 2: Store the Tree object
        tree.store(objectsDir);
        String treeHash = tree.computeHash();

        // Step 3: Determine the parent commit (current HEAD)
        String parentHash = resolveHead();

        // Step 4: Create and store the Commit object
        Commit commit = new Commit(treeHash, parentHash, message);
        commit.store(objectsDir);
        String commitHash = commit.computeHash();

        // Step 5: Update HEAD to point to this commit
        updateHead(commitHash);

        // Step 6: Clear the index
        index.clear();

        System.out.println("[" + DEFAULT_BRANCH + " " + commitHash.substring(0, 7) + "] " + message);
        System.out.println(" " + tree.getEntries().size() + " file(s) committed.");
    }

    // ========================================================================
    // LOG — Display commit history
    // ========================================================================

    /**
     * Displays the commit history starting from HEAD.
     *
     * Traverses the linked list of commits by following parent hashes.
     * Each commit is printed with its hash, date, and message.
     *
     * @throws IOException if commit objects cannot be read
     */
    public void log() throws IOException {
        ensureInitialized();

        String currentHash = resolveHead();

        if (currentHash == null) {
            System.out.println("No commits yet.");
            return;
        }

        System.out.println("=== Commit History ===");
        System.out.println();

        // Walk the commit chain: HEAD → parent → grandparent → ... → initial
        while (currentHash != null) {
            Path commitPath = objectsDir.resolve(currentHash);
            if (!Files.exists(commitPath)) {
                System.out.println("Error: Corrupt repository — missing commit object " + currentHash);
                break;
            }

            String content = Files.readString(commitPath, StandardCharsets.UTF_8);
            Commit commit = Commit.deserialize(content);

            // Display commit info
            System.out.println("commit " + currentHash);
            System.out.println("Date:   " + commit.getDate());
            System.out.println("\n    " + commit.getMessage());
            System.out.println();

            // Move to parent commit
            currentHash = commit.getParentHash();
        }
    }

    // ========================================================================
    // STATUS — Show working directory status
    // ========================================================================

    /**
     * Displays the status of the working directory.
     *
     * Compares three states:
     * 1. HEAD commit tree — the last committed snapshot
     * 2. Index — the current staging area
     * 3. Working directory — actual files on disk
     *
     * Reports:
     * - Staged files: in the index but not yet committed
     * - Modified files: changed in working dir vs. last commit/index
     * - Untracked files: in working dir but not in index or last commit
     *
     * @throws IOException if files cannot be read
     */
    public void status() throws IOException {
        ensureInitialized();

        // Load the index
        Index index = new Index(indexPath);
        index.load();
        Map<String, String> staged = index.getEntries();

        // Load the last committed tree (if any)
        Map<String, String> committed = getCommittedFiles();

        // Scan working directory for all files
        Map<String, String> workingDir = scanWorkingDirectory();

        // --- Staged files (in index, different from or absent in HEAD commit) ---
        Set<String> stagedFiles = new TreeSet<>();
        for (Map.Entry<String, String> entry : staged.entrySet()) {
            String path = entry.getKey();
            String indexHash = entry.getValue();
            String commitHash = committed.get(path);
            // Staged if: new file or content differs from last commit
            if (commitHash == null || !commitHash.equals(indexHash)) {
                stagedFiles.add(path + (commitHash == null ? " (new file)" : " (modified)"));
            }
        }

        // --- Modified files (in working dir, tracked, but different hash) ---
        Set<String> modifiedFiles = new TreeSet<>();
        // Compare working dir against committed + staged files
        Map<String, String> tracked = new TreeMap<>(committed);
        tracked.putAll(staged); // staged entries override committed
        for (Map.Entry<String, String> entry : tracked.entrySet()) {
            String path = entry.getKey();
            String trackedHash = entry.getValue();
            String wdHash = workingDir.get(path);
            if (wdHash == null) {
                modifiedFiles.add(path + " (deleted)");
            } else if (!wdHash.equals(trackedHash)) {
                modifiedFiles.add(path + " (modified)");
            }
        }

        // --- Untracked files (in working dir, not in index or committed) ---
        Set<String> untrackedFiles = new TreeSet<>();
        for (String path : workingDir.keySet()) {
            if (!staged.containsKey(path) && !committed.containsKey(path)) {
                untrackedFiles.add(path);
            }
        }

        // --- Print status report ---
        System.out.println("On branch " + DEFAULT_BRANCH);
        System.out.println();

        if (stagedFiles.isEmpty() && modifiedFiles.isEmpty() && untrackedFiles.isEmpty()) {
            System.out.println("Nothing to commit, working tree clean.");
            return;
        }

        if (!stagedFiles.isEmpty()) {
            System.out.println("Changes to be committed:");
            for (String f : stagedFiles) {
                System.out.println("\t" + f);
            }
            System.out.println();
        }

        if (!modifiedFiles.isEmpty()) {
            System.out.println("Changes not staged for commit:");
            for (String f : modifiedFiles) {
                System.out.println("\t" + f);
            }
            System.out.println();
        }

        if (!untrackedFiles.isEmpty()) {
            System.out.println("Untracked files:");
            for (String f : untrackedFiles) {
                System.out.println("\t" + f);
            }
            System.out.println();
        }
    }

    // ========================================================================
    // PRIVATE HELPERS
    // ========================================================================

    /**
     * Ensures the repository has been initialized.
     * @throws IOException if .minigit directory does not exist
     */
    private void ensureInitialized() throws IOException {
        if (!Files.exists(minigitDir)) {
            throw new IOException("Not a Mini-Git repository. Run 'init' first.");
        }
    }

    /**
     * Resolves the current HEAD to a commit hash.
     *
     * HEAD contains a symbolic reference like "ref: refs/heads/main".
     * This method follows the reference to get the actual commit hash.
     *
     * @return the commit hash, or null if no commits exist yet
     * @throws IOException if HEAD cannot be read
     */
    private String resolveHead() throws IOException {
        if (!Files.exists(headFile)) {
            return null;
        }

        String headContent = Files.readString(headFile, StandardCharsets.UTF_8).trim();

        if (headContent.startsWith("ref: ")) {
            // Symbolic reference — resolve the branch file
            String refPath = headContent.substring(5);
            Path branchFile = minigitDir.resolve(refPath);
            if (!Files.exists(branchFile)) {
                return null; // Branch exists but has no commits yet
            }
            return Files.readString(branchFile, StandardCharsets.UTF_8).trim();
        }

        // Direct hash (detached HEAD — not implemented, but handled for safety)
        return headContent.isEmpty() ? null : headContent;
    }

    /**
     * Updates HEAD to point to a new commit hash.
     * Follows the symbolic reference in HEAD to update the branch file.
     *
     * @param commitHash the new commit hash
     * @throws IOException if the reference cannot be updated
     */
    private void updateHead(String commitHash) throws IOException {
        String headContent = Files.readString(headFile, StandardCharsets.UTF_8).trim();

        if (headContent.startsWith("ref: ")) {
            String refPath = headContent.substring(5);
            Path branchFile = minigitDir.resolve(refPath);
            Files.writeString(branchFile, commitHash + "\n", StandardCharsets.UTF_8);
        } else {
            // Detached HEAD — write directly
            Files.writeString(headFile, commitHash + "\n", StandardCharsets.UTF_8);
        }
    }

    /**
     * Retrieves the file→hash map from the last committed Tree.
     * @return map of filePath → blobHash, empty if no commits
     * @throws IOException if objects cannot be read
     */
    private Map<String, String> getCommittedFiles() throws IOException {
        String headHash = resolveHead();
        if (headHash == null) {
            return new TreeMap<>();
        }

        // Read the commit object
        Path commitPath = objectsDir.resolve(headHash);
        String commitContent = Files.readString(commitPath, StandardCharsets.UTF_8);
        Commit commit = Commit.deserialize(commitContent);

        // Read the tree object
        Path treePath = objectsDir.resolve(commit.getTreeHash());
        String treeContent = Files.readString(treePath, StandardCharsets.UTF_8);
        Tree tree = Tree.deserialize(treeContent);

        return new TreeMap<>(tree.getEntries());
    }

    /**
     * Scans the working directory for all files, computing their hashes.
     * Ignores the .minigit directory and hidden files.
     *
     * @return map of relative filePath → current SHA-1 hash
     * @throws IOException if files cannot be read
     */
    private Map<String, String> scanWorkingDirectory() throws IOException {
        Map<String, String> files = new TreeMap<>();
        scanDirectoryRecursive(rootDir, files);
        return files;
    }

    /**
     * Recursively scans a directory, computing hashes for all non-hidden files.
     */
    private void scanDirectoryRecursive(Path dir, Map<String, String> files) throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path entry : stream) {
                String name = entry.getFileName().toString();

                // Skip hidden files/directories and the .minigit directory
                if (name.startsWith(".")) {
                    continue;
                }

                if (Files.isDirectory(entry)) {
                    scanDirectoryRecursive(entry, files);
                } else if (Files.isRegularFile(entry)) {
                    String relativePath = rootDir.relativize(entry).toString().replace('\\', '/');
                    String hash = HashUtil.sha1File(entry);
                    files.put(relativePath, hash);
                }
            }
        }
    }
}
