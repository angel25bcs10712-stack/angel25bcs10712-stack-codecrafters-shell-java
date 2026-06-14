import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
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

            if (input.equals("exit 0")) {
                System.exit(0);
            }

            executeCommand(input);
        }

        scanner.close();
    }

    private static void executeCommand(String input) {
        String[] tokens = input.split("\\s+");
        List<String> rawArgs = new ArrayList<>(Arrays.asList(tokens));

        List<String> commandArgs = new ArrayList<>();

        String stdoutFile = null;
        String stderrFile = null;

        boolean appendStdout = false;
        boolean appendStderr = false;

        for (int i = 0; i < rawArgs.size(); i++) {
            String arg = rawArgs.get(i);

            if (arg.equals(">") || arg.equals("1>")) {
                if (i + 1 < rawArgs.size()) {
                    stdoutFile = rawArgs.get(++i);
                    appendStdout = false;
                }
            } else if (arg.equals(">>") || arg.equals("1>>")) {
                if (i + 1 < rawArgs.size()) {
                    stdoutFile = rawArgs.get(++i);
                    appendStdout = true;
                }
            } else if (arg.equals("2>")) {
                if (i + 1 < rawArgs.size()) {
                    stderrFile = rawArgs.get(++i);
                    appendStderr = false;
                }
            } else if (arg.equals("2>>")) {
                if (i + 1 < rawArgs.size()) {
                    stderrFile = rawArgs.get(++i);
                    appendStderr = true;
                }
            } else {
                commandArgs.add(arg);
            }
        }

        if (commandArgs.isEmpty()) {
            return;
        }

        String cmd = commandArgs.get(0);

        // Built-in echo
        if (cmd.equals("echo")) {
            String output = String.join(" ", commandArgs.subList(1, commandArgs.size()));

            if (stdoutFile != null) {
                try {
                    File file = new File(stdoutFile);

                    if (file.getParentFile() != null) {
                        file.getParentFile().mkdirs();
                    }

                    if (appendStdout) {
                        Files.write(
                                file.toPath(),
                                (output + "\n").getBytes(),
                                StandardOpenOption.CREATE,
                                StandardOpenOption.APPEND
                        );
                    } else {
                        Files.write(
                                file.toPath(),
                                (output + "\n").getBytes(),
                                StandardOpenOption.CREATE,
                                StandardOpenOption.TRUNCATE_EXISTING
                        );
                    }
                } catch (IOException ignored) {
                }
            } else {
                System.out.println(output);
            }
            return;
        }

        try {
            ProcessBuilder pb = new ProcessBuilder(commandArgs);

            // stdout redirection
            if (stdoutFile != null) {
                File file = new File(stdoutFile);

                if (file.getParentFile() != null) {
                    file.getParentFile().mkdirs();
                }

                if (appendStdout) {
                    pb.redirectOutput(ProcessBuilder.Redirect.appendTo(file));
                } else {
                    pb.redirectOutput(ProcessBuilder.Redirect.to(file));
                }
            } else {
                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            }

            // stderr redirection
            if (stderrFile != null) {
                File file = new File(stderrFile);

                if (file.getParentFile() != null) {
                    file.getParentFile().mkdirs();
                }

                if (appendStderr) {
                    pb.redirectError(ProcessBuilder.Redirect.appendTo(file));
                } else {
                    pb.redirectError(ProcessBuilder.Redirect.to(file));
                }
            } else {
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            }

            Process process = pb.start();
            process.waitFor();

        } catch (IOException e) {
            System.out.println(cmd + ": command not found");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}