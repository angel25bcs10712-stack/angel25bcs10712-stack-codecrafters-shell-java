import java.io.File;
import java.util.Scanner;

public class Main {
    // Force path tracking to use Unix-style slashes
    private static String currentWorkingDirectory = System.getProperty("user.dir").replace("\\", "/");

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            if (!scanner.hasNextLine()) break;

            String input = scanner.nextLine().trim();
            if (input.isEmpty()) continue;

            String[] argsList = input.split("\\s+");
            String command = argsList[0];

            switch (command) {
                case "exit":
                    System.exit(0);
                    break;

                case "pwd":
                    System.out.println(currentWorkingDirectory);
                    break;

                case "cd":
                    handleCd(argsList);
                    break;

                case "type":
                    handleType(argsList);
                    break;

                default:
                    System.out.println(command + ": command not found");
                    break;
            }
        }
    }

    private static void handleCd(String[] args) {
        if (args.length < 2) {
            return;
        }

        String targetPath = args[1];
        File directory = new File(targetPath);

        if (directory.exists() && directory.isDirectory()) {
            // Keep the absolute path unified with forward slashes for the Linux runner
            currentWorkingDirectory = directory.getAbsolutePath().replace("\\", "/");
        } else {
            System.out.println("cd: " + targetPath + ": No such file or directory");
        }
    }

    private static void handleType(String[] args) {
        if (args.length < 2) return;
        String cmdToCheck = args[1];

        if (cmdToCheck.equals("echo") || cmdToCheck.equals("exit") || cmdToCheck.equals("type") || cmdToCheck.equals("pwd") || cmdToCheck.equals("cd")) {
            System.out.println(cmdToCheck + " is a shell builtin");
        } else {
            System.out.println(cmdToCheck + ": not found");
        }
    }
}
