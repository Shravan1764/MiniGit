# Mini-Git — A Minimal Version Control System

A command-line version control system built from scratch using **pure Core Java (11+)**.
No external dependencies, frameworks, or build tools — just the Java standard library.

## Architecture

```
.minigit/
├── objects/     # Content-addressable object store (Blobs, Trees, Commits)
├── refs/
│   └── heads/
│       └── main # Latest commit hash on the 'main' branch
├── HEAD         # Symbolic reference → refs/heads/main
└── index        # Staging area (path → blob-hash mappings)
```

### Merkle Tree Structure

Every commit forms a **Merkle tree**, ensuring data integrity:

```
Commit (SHA-1)
  └── Tree (SHA-1 of all entries)
        ├── Blob: src/Main.java (SHA-1 of file contents)
        ├── Blob: README.md     (SHA-1 of file contents)
        └── Blob: lib/Utils.java (SHA-1 of file contents)
```

- **Blob**: Stores raw file contents, identified by SHA-1 hash
- **Tree**: Maps file paths to blob hashes (directory snapshot)
- **Commit**: Points to a tree + parent commit, forming a linked chain

If any file changes, its blob hash changes → tree hash changes → commit hash changes.
This cascading property makes the entire history **tamper-evident**.

## How to Compile

```bash
# From the project root directory
javac -d out src/minigit/*.java
```

This compiles all Java source files into the `out/` directory.

## How to Run

All commands are run from the **project root directory** (where you want the repository):

```bash
# Initialize a new repository
java -cp out minigit.Main init

# Stage a file
java -cp out minigit.Main add <filepath>

# Commit staged changes
java -cp out minigit.Main commit "Your commit message"

# View commit history
java -cp out minigit.Main log

# Check working directory status
java -cp out minigit.Main status
```

## Example Session

```bash
# 1. Initialize
java -cp out minigit.Main init
# → Initialized empty Mini-Git repository in /path/to/.minigit

# 2. Create a file and stage it
echo "Hello World" > hello.txt
java -cp out minigit.Main add hello.txt
# → Staged: hello.txt [a0b65e4]

# 3. Commit
java -cp out minigit.Main commit "Initial commit"
# → [main a1b2c3d] Initial commit
# →  1 file(s) committed.

# 4. View history
java -cp out minigit.Main log
# → === Commit History ===
# → commit a1b2c3d...
# → Date:   2024-01-15T10:30:00.000+05:30
# →     Initial commit

# 5. Check status
java -cp out minigit.Main status
# → On branch main
# → Nothing to commit, working tree clean.
```

## Project Structure

| File | Description |
|------|-------------|
| `Main.java` | CLI entry point — parses commands and delegates to Repository |
| `Repository.java` | Core orchestrator — init, add, commit, log, status operations |
| `HashUtil.java` | SHA-1 hashing utility using `java.security.MessageDigest` |
| `Blob.java` | Represents a file content object (Merkle tree leaf node) |
| `Tree.java` | Represents a directory snapshot (Merkle tree internal node) |
| `Index.java` | Staging area — intermediate layer between working dir and commits |
| `Commit.java` | Commit object — root of the Merkle tree for a given snapshot |

## Design Principles

- **Content-Addressable Storage**: Objects are stored by their SHA-1 hash, enabling deduplication
- **Merkle Tree Integrity**: Any change cascades through the tree, making the history tamper-evident
- **Separation of Concerns**: Each class has a single, well-defined responsibility
- **No External Dependencies**: Built entirely with `java.io`, `java.nio`, `java.security`, `java.util`
