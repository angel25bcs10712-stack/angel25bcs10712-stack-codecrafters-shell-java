import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Scanner;
import java.util.ArrayList;
import java.util.List;

public class Main {
    private static String currentWorkingDirectory = System.getProperty("user.dir").replace("\\", "/");

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        PrintStream originalOut = System.out;

        while (true) {
            System.setOut(originalOut);
            System.out.print("$ ");
            
            if (!scanner.hasNextLine()) {
                break;
            }

            String input = scanner.nextLine().trim();
            if (input.isEmpty()) continue;

            List<String> argsList = parseArguments(input);
            if (argsList.isEmpty()) continue;

            // Handle Redirection Check (> or 1>)
            String redirectFile = null;
            int redirectIndex = -1;

            for (int i = 0; i < argsList.size(); i++) {
                String arg = argsList.get(i);
                if (arg.equals(">") || arg.equals("1>")) {
                    if (i + 1 < argsList.size()) {
                        redirectFile = argsList.get(i + 1);
                        redirectIndex = i;
                        break;
                    }
                }
            }

            List<String> commandArgs = argsList;
            PrintStream fileOutStream = null;

            if (redirectIndex != -1) {
                commandArgs = argsList.subList(0, redirectIndex);
                try {
                    File file = redirectFile.startsWith("/") ? new File(redirectFile) : new File(currentWorkingDirectory, redirectFile);
                    if (file.getParentFile() != null) {
                        file.getParentFile().mkdirs();
                    }
                    fileOutStream = new PrintStream(file);
                    System.setOut(fileOutStream);
                } catch (Exception e) {
                    continue;
                }
            }

            if (commandArgs.isEmpty()) {
                if (fileOutStream != null) fileOutStream.close();
                continue;
            }

            String command = commandArgs.get(0);

            try {
                switch (command) {
                    case "exit":
                        if (fileOutStream != null) fileOutStream.close();
                        System.exit(0);
                        break;

                    case "pwd":
                        System.out.println(currentWorkingDirectory);
                        break;

                    case "cd":
                        handleCd(commandArgs);
                        break;

                    case "type":
                        handleType(commandArgs);
                        break;

                    case "echo":
                        handleEcho(commandArgs);
                        break;

                    case "cat":
                        handleCat(commandArgs);
                        break;

                    default:
                        String executablePath = findInPath(command);
                        if (executablePath != null) {
                            // Fix: Pass the literal command to match Arg #0 expectations if found via PATH lookup
                            String runCmd = (command.startsWith("/") || command.startsWith(".")) ? executablePath : command;
                            runExternalProgram(runCmd, commandArgs, redirectIndex != -1, redirectFile);
                        } else {
                            System.out.println(command + ": command not found");
                        }
                        break;
                }
            } catch (Exception e) {
                // Keep shell alive
            } finally {
                if (fileOutStream != null) {
                    fileOutStream.close();
                }
            }
        }
    }

    private static List<String> parseArguments(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean hasContent = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\\' && !inSingleQuotes && !inDoubleQuotes) {
                if (i + 1 < input.length()) {
                    i++; 
                    currentArg.append(input.charAt(i));
                    hasContent = true;
                }
            } 
            else if (c == '\\' && inDoubleQuotes) {
                if (i + 1 < input.length()) {
                    char next = input.charAt(i + 1);
                    if (next == '"' || next == '\\' || next == '$' || next == '`') {
                        i++; 
                        currentArg.append(next);
                    } else {
                        currentArg.append(c);
                    }
                    hasContent = true;
                } else {
                    currentArg.append(c);
                    hasContent = true;
                }
            }
            else if (c == '\'' && !inDoubleQuotes) {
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
                hasContent = true;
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
                } else {
                    System.err.println("cat: " + targetPath + ": No such file or directory");
                }
            } catch (Exception e) {
                // Ignore silently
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
        if (command.startsWith("/") || command.startsWith(".")) {
            File file = command.startsWith("/") ? new File(command) : new File(currentWorkingDirectory, command);
            if (file.exists()) {
                return file.getAbsolutePath().replace("\\", "/");
            }
            return null;
        }

        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;

        String[] paths = pathEnv.split(":");
        for (String path : paths) {
            if (path.isEmpty()) continue;
            
            String cleanDir = path.replace("\\", "/");
            File dir = new File(cleanDir);
            
            if (dir.exists() && dir.isDirectory()) {
                String[] files = dir.list();
                if (files != null) {
                    for (String f : files) {
                        if (f.equals(command)) {
                            return cleanDir.endsWith("/") ? cleanDir + command : cleanDir + "/" + command;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static void runExternalProgram(String executableCommand, List<String> fullArgs, boolean redirect, String redirectFile) {
        try {
            List<String> commandList = new ArrayList<>();
            commandList.add(executableCommand);
            for (int i = 1; i < fullArgs.size(); i++) {
                commandList.add(fullArgs.get(i));
            }

            ProcessBuilder pb = new ProcessBuilder(commandList);
            pb.directory(new File(currentWorkingDirectory));
            
            if (redirect) {
                File file = redirectFile.startsWith("/") ? new File(redirectFile) : new File(currentWorkingDirectory, redirectFile);
                pb.redirectOutput(file);
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            } else {
                pb.redirectErrorStream(true);
            }
            
            Process process = pb.start();
            
            if (!redirect) {
                try (InputStream is = process.getInputStream();
                     Scanner s = new Scanner(is)) {
                    while (s.hasNextLine()) {
                        System.out.println(s.nextLine());
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            System.out.println(fullArgs.get(0) + ": command not found");
        }
    }
}
