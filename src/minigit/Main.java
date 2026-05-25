package minigit;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * CLI entry point for the Mini-Git Version Control System.
 *
 * Supported commands:
 *   java Main init                  — Initialize a new repository
 *   java Main add <filepath>        — Stage a file for commit
 *   java Main commit <message>      — Create a new commit
 *   java Main log                   — Show commit history
 *   java Main status                — Show working directory status
 *
 * Usage: Compile and run from the project root directory.
 */
public class Main {

    public static void main(String[] args) {
        if (args.length == 0) {
            printUsage();
            System.exit(1);
        }

        // Repository is rooted in the current working directory
        Path rootDir = Paths.get(System.getProperty("user.dir"));
        Repository repo = new Repository(rootDir);

        String command = args[0].toLowerCase();

        try {
            switch (command) {
                case "init":
                    repo.init();
                    break;

                case "add":
                    if (args.length < 2) {
                        System.out.println("Error: Missing file path.");
                        System.out.println("Usage: java Main add <filepath>");
                        System.exit(1);
                    }
                    repo.add(args[1]);
                    break;

                case "commit":
                    if (args.length < 2) {
                        System.out.println("Error: Missing commit message.");
                        System.out.println("Usage: java Main commit <message>");
                        System.exit(1);
                    }
                    // Join remaining args as the commit message
                    StringBuilder message = new StringBuilder();
                    for (int i = 1; i < args.length; i++) {
                        if (i > 1) message.append(" ");
                        message.append(args[i]);
                    }
                    repo.commit(message.toString());
                    break;

                case "log":
                    repo.log();
                    break;

                case "status":
                    repo.status();
                    break;

                default:
                    System.out.println("Error: Unknown command '" + command + "'");
                    printUsage();
                    System.exit(1);
            }
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * Prints the usage guide for all supported commands.
     */
    private static void printUsage() {
        System.out.println();
        System.out.println("+==================================================+");
        System.out.println("|        Mini-Git -- Version Control System        |");
        System.out.println("+==================================================+");
        System.out.println();
        System.out.println("Usage: java Main <command> [arguments]");
        System.out.println();
        System.out.println("Commands:");
        System.out.println("  init                Initialize a new repository");
        System.out.println("  add <filepath>      Stage a file for the next commit");
        System.out.println("  commit <message>    Record staged changes as a new commit");
        System.out.println("  log                 Display the commit history");
        System.out.println("  status              Show working directory status");
        System.out.println();
    }
}
