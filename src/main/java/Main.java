import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");

            if (!scanner.hasNextLine()) {
                break;
            }

            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            executeCommand(input);
        }

        scanner.close();
    }

    private static void executeCommand(String input) {
        List<String> tokens = splitTokens(input);
        if (tokens.isEmpty()) {
            return;
        }

        List<String> commandArgs = new ArrayList<>();
        String stdoutFile = null;
        String stderrFile = null;
        boolean appendStdout = false;
        boolean appendStderr = false;

        for (int i = 0; i < tokens.size(); i++) {
            String token = tokens.get(i);

            if (token.equals(">") || token.equals("1>")) {
                if (i + 1 < tokens.size()) {
                    stdoutFile = tokens.get(++i);
                    appendStdout = false;
                }
            } else if (token.equals(">>") || token.equals("1>>")) {
                if (i + 1 < tokens.size()) {
                    stdoutFile = tokens.get(++i);
                    appendStdout = true;
                }
            } else if (token.equals("2>")) {
                if (i + 1 < tokens.size()) {
                    stderrFile = tokens.get(++i);
                    appendStderr = false;
                }
            } else if (token.equals("2>>")) {
                if (i + 1 < tokens.size()) {
                    stderrFile = tokens.get(++i);
                    appendStderr = true;
                }
            } else {
                commandArgs.add(token);
            }
        }

        if (commandArgs.isEmpty()) {
            return;
        }

        String command = commandArgs.get(0);
        if (command.equals("exit") && commandArgs.size() == 2 && commandArgs.get(1).equals("0")) {
            System.exit(0);
        }

        if (command.equals("echo")) {
            executeEcho(commandArgs.subList(1, commandArgs.size()), stdoutFile, appendStdout, stderrFile, appendStderr);
        } else {
            executeProcess(commandArgs, stdoutFile, appendStdout, stderrFile, appendStderr);
        }
    }

    private static List<String> splitTokens(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
                continue;
            }

            if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
                continue;
            }

            if (c == '\\' && !inSingleQuote) {
                if (i + 1 < input.length()) {
                    current.append(input.charAt(++i));
                }
                continue;
            }

            if (Character.isWhitespace(c) && !inSingleQuote && !inDoubleQuote) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                continue;
            }

            current.append(c);
        }

        if (current.length() > 0) {
            tokens.add(current.toString());
        }

        return tokens;
    }

    private static void executeEcho(List<String> args, String stdoutFile, boolean appendStdout, String stderrFile, boolean appendStderr) {
        String output = String.join(" ", args);

        if (stderrFile != null) {
            ensureParentDirectories(stderrFile);
            try {
                File file = new File(stderrFile);
                if (appendStderr) {
                    Files.write(
                            file.toPath(),
                            new byte[0],
                            StandardOpenOption.CREATE,
                            StandardOpenOption.APPEND
                    );
                } else {
                    Files.write(
                            file.toPath(),
                            new byte[0],
                            StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING
                    );
                }
            } catch (IOException ignored) {
            }
        }

        if (stdoutFile != null) {
            ensureParentDirectories(stdoutFile);
            Path targetFile = Path.of(stdoutFile);
            try {
                Files.write(
                        targetFile,
                        (output + System.lineSeparator()).getBytes(),
                        StandardOpenOption.CREATE,
                        appendStdout ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING
                );
            } catch (IOException ignored) {
            }
        } else {
            System.out.println(output);
        }
    }

    private static void executeProcess(List<String> commandArgs, String stdoutFile, boolean appendStdout, String stderrFile, boolean appendStderr) {
        ProcessBuilder processBuilder = new ProcessBuilder(commandArgs);

        if (stdoutFile != null) {
            File outputFile = new File(stdoutFile);
            ensureParentDirectories(outputFile);
            processBuilder.redirectOutput(appendStdout
                    ? ProcessBuilder.Redirect.appendTo(outputFile)
                    : ProcessBuilder.Redirect.to(outputFile));
        } else {
            processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        }

        if (stderrFile != null) {
            File errorFile = new File(stderrFile);
            ensureParentDirectories(errorFile);
            processBuilder.redirectError(appendStderr
                    ? ProcessBuilder.Redirect.appendTo(errorFile)
                    : ProcessBuilder.Redirect.to(errorFile));
        } else {
            processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
        }

        try {
            Process process = processBuilder.start();
            process.waitFor();
        } catch (IOException | InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static void ensureParentDirectories(String filePath) {
        ensureParentDirectories(new File(filePath));
    }

    private static void ensureParentDirectories(File file) {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
    }
}
