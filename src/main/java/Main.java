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
                    String executablePath = findInPath(command);
                    if (executablePath != null) {
                        runExternalProgram(command, argsList);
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
        File directory;

        // 1. Handle Home Directory Tilde expansion
        if (targetPath.equals("~")) {
            String homeDir = System.getenv("HOME");
            if (homeDir == null) homeDir = System.getProperty("user.home");
            directory = new File(homeDir);
        } else if (targetPath.startsWith("~/")) {
            String homeDir = System.getenv("HOME");
            if (homeDir == null) homeDir = System.getProperty("user.home");
            directory = new File(homeDir, targetPath.substring(2));
        } 
        // 2. Handle Absolute Paths
        else if (targetPath.startsWith("/")) {
            directory = new File(targetPath);
        } 
        // 3. Handle Relative Paths
        else {
            directory = new File(currentWorkingDirectory, targetPath);
        }

        try {
            File canonicalDir = directory.getCanonicalFile();
            if (canonicalDir.exists() && canonicalDir.isDirectory()) {
                currentWorkingDirectory = canonicalDir.getAbsolutePath().replace("\\", "/");
            } else {
                System.out.println("cd: " + targetPath + ": No such file or directory");
            }
        } catch (Exception e) {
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

    private static String findInPath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;

        String[] paths = pathEnv.split(":");
        for (String path : paths) {
            File file = new File(path, command);
            if (file.exists() && file.isFile() && file.canExecute()) {
                return file.getAbsolutePath().replace("\\", "/");
            }
        }
        return null;
    }

    private static void runExternalProgram(String commandName, String[] fullArgs) {
        try {
            List<String> commandList = new ArrayList<>();
            commandList.add(commandName);
            for (int i = 1; i < fullArgs.length; i++) {
                commandList.add(fullArgs[i]);
            }

            ProcessBuilder pb = new ProcessBuilder(commandList);
            pb.directory(new File(currentWorkingDirectory));
            pb.redirectErrorStream(true);
            
            Process process = pb.start();
            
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
