import java.io.File;
import java.io.InputStream;
import java.util.Scanner;
import java.util.ArrayList;
import java.util.List;

public class Main {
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
                    // If it's not a builtin, check if it's an external executable in the PATH
                    String executablePath = findInPath(command);
                    if (executablePath != null) {
                        runExternalProgram(executablePath, argsList);
                    } else {
                        System.out.println(command + ": command not found");
                    }
                    break;
            }
        }
    }

    private static void handleCd(String[] args) {
        if (args.length < 2) return;

        String targetPath = args[1];
        File directory = new File(targetPath);

        if (directory.exists() && directory.isDirectory()) {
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
            return;
        }

        String executablePath = findInPath(cmdToCheck);
        if (executablePath != null) {
            System.out.println(cmdToCheck + " is " + executablePath);
        } else {
            System.out.println(cmdToCheck + ": not found");
        }
    }

    // Helper method to look up a command inside the system PATH environment variable
    private static String findInPath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;

        // CodeCrafters runners use standard colon (:) dividers on Linux
        String[] paths = pathEnv.split(":");
        for (String path : paths) {
            File file = new File(path, command);
            if (file.exists() && file.isFile()) {
                return file.getAbsolutePath().replace("\\", "/");
            }
        }
        return null;
    }

    // Helper method to spawn a process and stream its output back to the terminal
    private static void runExternalProgram(String executable, String[] fullArgs) {
        try {
            List<String> commandList = new ArrayList<>();
            commandList.add(executable);
            for (int i = 1; i < fullArgs.length; i++) {
                commandList.add(fullArgs[i]);
            }

            ProcessBuilder pb = new ProcessBuilder(commandList);
            pb.directory(new File(currentWorkingDirectory));
            pb.redirectErrorStream(true); // Combine stdout and stderr
            
            Process process = pb.start();
            
            // Read and print the program's output back to our shell terminal
            try (InputStream is = process.getInputStream();
                 Scanner s = new Scanner(is)) {
                while (s.hasNextLine()) {
                    System.out.println(s.nextLine());
                }
            }
            process.waitFor();
        } catch (Exception e) {
            System.out.println(fullArgs[0] + ": command not found");
        }
    }
}
