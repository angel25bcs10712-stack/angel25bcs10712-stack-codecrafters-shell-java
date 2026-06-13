import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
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

            List<String> argsList = parseArguments(input);
            if (argsList.isEmpty()) continue;
            
            String command = argsList.get(0);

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

                case "echo":
                    handleEcho(argsList);
                    break;

                case "cat":
                    handleCat(argsList);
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

    // Tokenizer updated to handle backslash escaping outside of quotes
    private static List<String> parseArguments(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean hasContent = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            // Handle backslash escape outside quotes
            if (c == '\\' && !inSingleQuotes && !inDoubleQuotes) {
                if (i + 1 < input.length()) {
                    i++; // Skip backslash, consume next character literally
                    currentArg.append(input.charAt(i));
                    hasContent = true;
                }
            } else if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                hasContent = true;
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                hasContent = true;
            } else if (Character.isWhitespace(c) && !inSingleQuotes && !inDoubleQuotes) {
                if (currentArg.length() > 0 || hasContent) {
                    args.add(currentArg.toString());
                    currentArg.setLength(0);
                    hasContent = false;
                }
            } else {
                currentArg.append(c);
            }
        }
        if (currentArg.length() > 0 || hasContent) {
            args.add(currentArg.toString());
        }
        return args;
    }

    private static void handleEcho(List<String> args) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < args.size(); i++) {
            sb.append(args.get(i));
            if (i < args.size() - 1) {
                sb.append(" ");
            }
        }
        System.out.println(sb.toString());
    }

    private static void handleCat(List<String> args) {
        if (args.size() < 2) return;
        for (int i = 1; i < args.size(); i++) {
            String targetPath = args.get(i);
            File file = targetPath.startsWith("/") ? new File(targetPath) : new File(currentWorkingDirectory, targetPath);
            try {
                if (file.exists() && file.isFile()) {
                    String content = new String(Files.readAllBytes(Paths.get(file.getAbsolutePath())));
                    System.out.print(content);
                }
            } catch (Exception e) {
                // Ignore exceptions silently
            }
        }
    }

    private static void handleCd(List<String> args) {
        if (args.size() < 2) return;

        String targetPath = args.get(1);
        File directory;

        if (targetPath.equals("~")) {
            String homeDir = System.getenv("HOME");
            if (homeDir == null) homeDir = System.getProperty("user.home");
            directory = new File(homeDir);
        } else if (targetPath.startsWith("~/")) {
            String homeDir = System.getenv("HOME");
            if (homeDir == null) homeDir = System.getProperty("user.home");
            directory = new File(homeDir, targetPath.substring(2));
        } else if (targetPath.startsWith("/")) {
            directory = new File(targetPath);
        } else {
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

    private static void handleType(List<String> args) {
        if (args.size() < 2) return;
        String cmdToCheck = args.get(1);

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

    private static void runExternalProgram(String commandName, List<String> fullArgs) {
        try {
            ProcessBuilder pb = new ProcessBuilder(fullArgs);
            pb.directory(new File(currentWorkingDirectory));
            pb.redirectErrorStream(true);
            
            Process process = pb.start();
            
            try (InputStream is = process.getInputStream();
                 Scanner s = new Scanner(is)) {
                while (s.hasNextLine()) {
                    System.out.println(s.nextLine());
      @'
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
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

            List<String> argsList = parseArguments(input);
            if (argsList.isEmpty()) continue;
            
            String command = argsList.get(0);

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

                case "echo":
                    handleEcho(argsList);
                    break;

                case "cat":
                    handleCat(argsList);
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

    // Tokenizer updated to handle backslash escaping outside of quotes
    private static List<String> parseArguments(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean hasContent = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            // Handle backslash escape outside quotes
            if (c == '\\' && !inSingleQuotes && !inDoubleQuotes) {
                if (i + 1 < input.length()) {
                    i++; // Skip backslash, consume next character literally
                    currentArg.append(input.charAt(i));
                    hasContent = true;
                }
            } else if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                hasContent = true;
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                hasContent = true;
            } else if (Character.isWhitespace(c) && !inSingleQuotes && !inDoubleQuotes) {
                if (currentArg.length() > 0 || hasContent) {
                    args.add(currentArg.toString());
                    currentArg.setLength(0);
                    hasContent = false;
                }
            } else {
                currentArg.append(c);
            }
        }
        if (currentArg.length() > 0 || hasContent) {
            args.add(currentArg.toString());
        }
        return args;
    }

    private static void handleEcho(List<String> args) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < args.size(); i++) {
            sb.append(args.get(i));
            if (i < args.size() - 1) {
                sb.append(" ");
            }
        }
        System.out.println(sb.toString());
    }

    private static void handleCat(List<String> args) {
        if (args.size() < 2) return;
        for (int i = 1; i < args.size(); i++) {
            String targetPath = args.get(i);
            File file = targetPath.startsWith("/") ? new File(targetPath) : new File(currentWorkingDirectory, targetPath);
            try {
                if (file.exists() && file.isFile()) {
                    String content = new String(Files.readAllBytes(Paths.get(file.getAbsolutePath())));
                    System.out.print(content);
                }
            } catch (Exception e) {
                // Ignore exceptions silently
            }
        }
    }

    private static void handleCd(List<String> args) {
        if (args.size() < 2) return;

        String targetPath = args.get(1);
        File directory;

        if (targetPath.equals("~")) {
            String homeDir = System.getenv("HOME");
            if (homeDir == null) homeDir = System.getProperty("user.home");
            directory = new File(homeDir);
        } else if (targetPath.startsWith("~/")) {
            String homeDir = System.getenv("HOME");
            if (homeDir == null) homeDir = System.getProperty("user.home");
            directory = new File(homeDir, targetPath.substring(2));
        } else if (targetPath.startsWith("/")) {
            directory = new File(targetPath);
        } else {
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

    private static void handleType(List<String> args) {
        if (args.size() < 2) return;
        String cmdToCheck = args.get(1);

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

    private static void runExternalProgram(String commandName, List<String> fullArgs) {
        try {
            ProcessBuilder pb = new ProcessBuilder(fullArgs);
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
            System.out.println(fullArgs.get(0) + ": command not found");
        }
    }
}
