import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {

    private static Path cwd = Path.of(System.getProperty("user.dir"));
    private static final List<Job> backgroundJobs = new ArrayList<>();

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            reapJobOutputBeforePrompt();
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

        boolean background = false;
        if (tokens.get(tokens.size() - 1).equals("&")) {
            background = true;
            tokens.remove(tokens.size() - 1);
        }

        if (tokens.contains("|")) {
            List<List<String>> pipelineSegments = splitPipelineSegments(tokens);
            if (!pipelineSegments.isEmpty()) {
                executePipeline(pipelineSegments, background);
                return;
            }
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

        if (commandArgs.get(commandArgs.size() - 1).equals("&")) {
            background = true;
            commandArgs.remove(commandArgs.size() - 1);
        }

        if (commandArgs.isEmpty()) {
            return;
        }

        String command = commandArgs.get(0);
        if (command.equals("exit")) {
            if (commandArgs.size() == 1) {
                System.exit(0);
            }
            if (commandArgs.size() == 2) {
                try {
                    System.exit(Integer.parseInt(commandArgs.get(1)));
                } catch (NumberFormatException ignored) {
                    System.exit(1);
                }
            }
            System.exit(0);
        }

        if (command.equals("cd")) {
            executeCd(commandArgs);
            return;
        }

        if (command.equals("pwd")) {
            executePwd(stdoutFile, appendStdout);
            return;
        }

        if (command.equals("jobs")) {
            executeJobs(stdoutFile, appendStdout);
            return;
        }

        if (command.equals("type") && commandArgs.size() > 1) {
            executeType(commandArgs.get(1), stdoutFile, appendStdout);
            return;
        }

        if (command.equals("echo")) {
            executeEcho(commandArgs.subList(1, commandArgs.size()), stdoutFile, appendStdout, stderrFile, appendStderr);
        } else {
            executeProcess(commandArgs, stdoutFile, appendStdout, stderrFile, appendStderr, background, String.join(" ", commandArgs));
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

            if (c == '|' && !inSingleQuote && !inDoubleQuote) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                tokens.add("|");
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

    private static List<List<String>> splitPipelineSegments(List<String> tokens) {
        List<List<String>> segments = new ArrayList<>();
        List<String> current = new ArrayList<>();

        for (String token : tokens) {
            if (token.equals("|")) {
                if (!current.isEmpty()) {
                    segments.add(new ArrayList<>(current));
                    current.clear();
                }
            } else {
                current.add(token);
            }
        }

        if (!current.isEmpty()) {
            segments.add(new ArrayList<>(current));
        }

        return segments;
    }

    private static void executeEcho(List<String> args, String stdoutFile, boolean appendStdout, String stderrFile, boolean appendStderr) {
        String output = String.join(" ", args);

        if (stderrFile != null) {
            Path errorPath = resolvePath(stderrFile);
            ensureParentDirectories(errorPath.toFile());
            try {
                if (appendStderr) {
                    Files.write(
                            errorPath,
                            new byte[0],
                            StandardOpenOption.CREATE,
                            StandardOpenOption.APPEND
                    );
                } else {
                    Files.write(
                            errorPath,
                            new byte[0],
                            StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING
                    );
                }
            } catch (IOException ignored) {
            }
        }

        if (stdoutFile != null) {
            Path targetFile = resolvePath(stdoutFile);
            ensureParentDirectories(targetFile.toFile());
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

    private static void executePwd(String stdoutFile, boolean appendStdout) {
        String output = cwd.toString();

        if (stdoutFile != null) {
            Path targetFile = resolvePath(stdoutFile);
            ensureParentDirectories(targetFile.toFile());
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

    private static void executeJobs(String stdoutFile, boolean appendStdout) {
        if (backgroundJobs.isEmpty()) {
            if (stdoutFile != null) {
                Path targetFile = resolvePath(stdoutFile);
                ensureParentDirectories(targetFile.toFile());
                try {
                    Files.write(
                            targetFile,
                            new byte[0],
                            StandardOpenOption.CREATE,
                            appendStdout ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING
                    );
                } catch (IOException ignored) {
                }
            }
            return;
        }

        String output = formatJobList(backgroundJobs, true);
        List<Job> completedJobs = reapJobs();

        if (stdoutFile != null) {
            Path targetFile = resolvePath(stdoutFile);
            ensureParentDirectories(targetFile.toFile());
            try {
                if (output.isEmpty()) {
                    Files.write(
                            targetFile,
                            new byte[0],
                            StandardOpenOption.CREATE,
                            appendStdout ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING
                    );
                } else {
                    Files.write(
                            targetFile,
                            (output + System.lineSeparator()).getBytes(),
                            StandardOpenOption.CREATE,
                            appendStdout ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING
                    );
                }
            } catch (IOException ignored) {
            }
        } else if (!output.isEmpty()) {
            System.out.println(output);
        }
    }

    private static List<Job> reapJobs() {
        List<Job> completedJobs = new ArrayList<>();
        for (Job job : backgroundJobs) {
            if (!job.process().isAlive()) {
                completedJobs.add(job);
            }
        }
        backgroundJobs.removeAll(completedJobs);
        updateJobMarkers();
        return completedJobs;
    }

    private static void addBackgroundJob(Job job) {
        int index = 0;
        while (index < backgroundJobs.size() && backgroundJobs.get(index).jobNumber() < job.jobNumber()) {
            index++;
        }
        backgroundJobs.add(index, job);
    }

    private static void updateJobMarkers() {
        for (Job job : backgroundJobs) {
            job.setMarker(" ");
        }

        int size = backgroundJobs.size();
        if (size == 0) {
            return;
        }

        if (size >= 2) {
            backgroundJobs.get(size - 2).setMarker("-");
        }
        backgroundJobs.get(size - 1).setMarker("+");
    }

    private static String formatJobList(List<Job> jobs, boolean showMarkers) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < jobs.size(); i++) {
            Job job = jobs.get(i);
            String marker = showMarkers ? job.marker() : " ";
            String status = job.process().isAlive() ? "Running" : "Done";
            String jobCommand = job.command() + (job.process().isAlive() ? " &" : "");
            builder.append(String.format("[%d]%s  %-24s%s", job.jobNumber(), marker, status, jobCommand));
            if (i < jobs.size() - 1) {
                builder.append(System.lineSeparator());
            }
        }
        return builder.toString();
    }

    private static void reapJobOutputBeforePrompt() {
        List<Job> completedJobs = reapJobs();
        if (!completedJobs.isEmpty()) {
            System.out.println(formatJobList(completedJobs, true));
        }
    }

    private static void executeType(String name, String stdoutFile, boolean appendStdout) {
        String output;
        if (isBuiltin(name)) {
            output = name + " is a shell builtin";
        } else {
            String path = findExecutableInPath(name);
            if (path != null) {
                output = name + " is " + path;
            } else {
                output = name + ": not found";
            }
        }

        if (stdoutFile != null) {
            Path targetFile = resolvePath(stdoutFile);
            ensureParentDirectories(targetFile.toFile());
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

    private static boolean isBuiltin(String name) {
        return name.equals("cd") || name.equals("pwd") || name.equals("jobs") || name.equals("echo") || name.equals("type") || name.equals("exit");
    }

    private static String findExecutableInPath(String name) {
        if (name.contains("/") || name.contains("\\")) {
            Path path = Path.of(name);
            if (!path.isAbsolute()) {
                path = cwd.resolve(path);
            }
            if (Files.isRegularFile(path) && Files.isExecutable(path)) {
                return path.normalize().toString();
            }
            return null;
        }

        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return null;
        }

        for (String dir : pathEnv.split(File.pathSeparator)) {
            if (dir.isEmpty()) {
                continue;
            }
            Path candidate = Path.of(dir).resolve(name);
            if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
                return candidate.normalize().toString();
            }
        }
        return null;
    }

    private static void executeProcess(List<String> commandArgs, String stdoutFile, boolean appendStdout, String stderrFile, boolean appendStderr, boolean background, String commandString) {
        ProcessBuilder processBuilder = new ProcessBuilder(commandArgs);
        processBuilder.directory(cwd.toFile());

        if (stdoutFile != null) {
            Path outputPath = resolvePath(stdoutFile);
            File outputFile = outputPath.toFile();
            ensureParentDirectories(outputFile);
            processBuilder.redirectOutput(appendStdout
                    ? ProcessBuilder.Redirect.appendTo(outputFile)
                    : ProcessBuilder.Redirect.to(outputFile));
        } else {
            processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        }

        if (stderrFile != null) {
            Path errorPath = resolvePath(stderrFile);
            File errorFile = errorPath.toFile();
            ensureParentDirectories(errorFile);
            processBuilder.redirectError(appendStderr
                    ? ProcessBuilder.Redirect.appendTo(errorFile)
                    : ProcessBuilder.Redirect.to(errorFile));
        } else {
            processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
        }

        try {
            Process process = processBuilder.start();
            if (background) {
                int jobNumber = allocateJobNumber();
                addBackgroundJob(new Job(jobNumber, process, commandString, " "));
                updateJobMarkers();
                System.out.println("[" + jobNumber + "] " + process.pid());
            } else {
                process.waitFor();
            }
        } catch (IOException e) {
            writeCommandNotFoundError(commandArgs.get(0), stderrFile, appendStderr);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static void executePipeline(List<List<String>> segments, boolean background) {
        int size = segments.size();
        if (size == 0) {
            return;
        }

        if (size == 1) {
            executeCommand(String.join(" ", segments.get(0)) + (background ? " &" : ""));
            return;
        }

        List<Process> processes = new ArrayList<>();
        List<Thread> streamThreads = new ArrayList<>();
        try {
            InputStream currentInput = null;
            for (int i = 0; i < size; i++) {
                List<String> segment = segments.get(i);
                boolean builtin = isBuiltin(segment.get(0));
                boolean last = i == size - 1;

                if (builtin) {
                    InputStream stageInput = currentInput == null ? InputStream.nullInputStream() : currentInput;
                    if (last) {
                        executeBuiltinToStream(segment, stageInput, System.out, System.err);
                        return;
                    }

                    PipedOutputStream pipeOut = new PipedOutputStream();
                    PipedInputStream nextInput = new PipedInputStream(pipeOut);
                    Thread builtinThread = new Thread(() -> {
                        try {
                            executeBuiltinToStream(segment, stageInput, pipeOut, System.err);
                        } finally {
                            try {
                                pipeOut.close();
                            } catch (IOException ignored) {
                            }
                        }
                    });
                    builtinThread.setDaemon(true);
                    builtinThread.start();
                    streamThreads.add(builtinThread);
                    currentInput = nextInput;
                    continue;
                }

                ProcessBuilder builder = new ProcessBuilder(segment);
                builder.directory(cwd.toFile());
                builder.redirectError(ProcessBuilder.Redirect.INHERIT);
                if (currentInput == null) {
                    builder.redirectInput(ProcessBuilder.Redirect.INHERIT);
                } else {
                    builder.redirectInput(ProcessBuilder.Redirect.PIPE);
                }
                builder.redirectOutput(last ? ProcessBuilder.Redirect.INHERIT : ProcessBuilder.Redirect.PIPE);

                Process process = builder.start();
                processes.add(process);

                if (currentInput != null) {
                    InputStream stageInput = currentInput;
                    Thread inThread = new Thread(() -> {
                        try (OutputStream processIn = process.getOutputStream()) {
                            copyStream(stageInput, processIn);
                        } catch (IOException ignored) {
                        }
                    });
                    inThread.setDaemon(true);
                    inThread.start();
                    streamThreads.add(inThread);
                }

                if (!last) {
                    PipedOutputStream pipeOut = new PipedOutputStream();
                    PipedInputStream nextInput = new PipedInputStream(pipeOut);
                    Thread outThread = new Thread(() -> {
                        try (OutputStream out = pipeOut; InputStream in = process.getInputStream()) {
                            copyStream(in, out);
                        } catch (IOException ignored) {
                        }
                    });
                    outThread.setDaemon(true);
                    outThread.start();
                    streamThreads.add(outThread);
                    currentInput = nextInput;
                }
            }

            if (!background) {
                for (Process process : processes) {
                    try {
                        process.waitFor();
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
                for (Thread thread : streamThreads) {
                    try {
                        thread.join();
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            } else if (!processes.isEmpty()) {
                Process lastProcess = processes.get(processes.size() - 1);
                int jobNumber = allocateJobNumber();
                addBackgroundJob(new Job(jobNumber, lastProcess, buildPipelineCommand(segments), " "));
                updateJobMarkers();
                System.out.println("[" + jobNumber + "] " + lastProcess.pid());
            }
        } catch (IOException e) {
            if (!segments.isEmpty() && !segments.get(0).isEmpty()) {
                writeCommandNotFoundError(segments.get(0).get(0), null, false);
            }
        }
    }

    private static String buildPipelineCommand(List<List<String>> segments) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < segments.size(); i++) {
            if (i > 0) {
                builder.append(" | ");
            }
            builder.append(String.join(" ", segments.get(i)));
        }
        return builder.toString();
    }

    private static void executeBuiltinToStream(List<String> commandArgs, InputStream stdin, OutputStream stdout, OutputStream stderr) {
        if (commandArgs.isEmpty()) {
            return;
        }

        String command = commandArgs.get(0);
        switch (command) {
            case "exit" -> {
                if (commandArgs.size() == 1) {
                    System.exit(0);
                }
                if (commandArgs.size() == 2) {
                    try {
                        System.exit(Integer.parseInt(commandArgs.get(1)));
                    } catch (NumberFormatException ignored) {
                        System.exit(1);
                    }
                }
                System.exit(0);
            }
            case "cd" -> executeCd(commandArgs);
            case "pwd" -> executePwdToStream(stdout);
            case "jobs" -> executeJobsToStream(stdout);
            case "type" -> {
                if (commandArgs.size() > 1) {
                    executeTypeToStream(commandArgs.get(1), stdout);
                }
            }
            case "echo" -> executeEchoToStream(commandArgs.subList(1, commandArgs.size()), stdout);
            default -> writeToStream(stderr, command + ": command not found");
        }
    }

    private static void executeEchoToStream(List<String> args, OutputStream stdout) {
        String output = String.join(" ", args);
        writeToStream(stdout, output);
    }

    private static void executePwdToStream(OutputStream stdout) {
        writeToStream(stdout, cwd.toString());
    }

    private static void executeJobsToStream(OutputStream stdout) {
        String output = formatJobList(backgroundJobs, true);
        if (!output.isEmpty()) {
            writeToStream(stdout, output);
        }
    }

    private static void executeTypeToStream(String name, OutputStream stdout) {
        String output;
        if (isBuiltin(name)) {
            output = name + " is a shell builtin";
        } else {
            String path = findExecutableInPath(name);
            if (path != null) {
                output = name + " is " + path;
            } else {
                output = name + ": not found";
            }
        }
        writeToStream(stdout, output);
    }

    private static void copyStream(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = in.read(buffer)) != -1) {
            out.write(buffer, 0, bytesRead);
            out.flush();
        }
    }

    private static void runExternalCommandWithInput(List<String> commandArgs, InputStream stdin, ProcessBuilder.Redirect stdoutRedirect, ProcessBuilder.Redirect stderrRedirect, boolean background, String commandString) throws IOException {
        ProcessBuilder processBuilder = new ProcessBuilder(commandArgs);
        processBuilder.directory(cwd.toFile());
        processBuilder.redirectOutput(stdoutRedirect);
        processBuilder.redirectError(stderrRedirect);
        processBuilder.redirectInput(ProcessBuilder.Redirect.PIPE);

        Process process = processBuilder.start();
        try (OutputStream processInput = process.getOutputStream()) {
            copyStream(stdin, processInput);
        } catch (IOException ignored) {
        }

        if (background) {
            int jobNumber = allocateJobNumber();
            addBackgroundJob(new Job(jobNumber, process, commandString, " "));
            updateJobMarkers();
            System.out.println("[" + jobNumber + "] " + process.pid());
        } else {
            try {
                process.waitFor();
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void writeToStream(OutputStream output, String text) {
        try {
            output.write((text + System.lineSeparator()).getBytes());
            output.flush();
        } catch (IOException ignored) {
        }
    }

    private static int allocateJobNumber() {
        int nextNumber = 1;
        for (Job job : backgroundJobs) {
            if (job.jobNumber() != nextNumber) {
                return nextNumber;
            }
            nextNumber++;
        }
        return nextNumber;
    }

    private static void writeCommandNotFoundError(String command, String stderrFile, boolean appendStderr) {
        String output = command + ": command not found";
        if (stderrFile != null) {
            Path errorPath = resolvePath(stderrFile);
            ensureParentDirectories(errorPath.toFile());
            try {
                Files.write(
                        errorPath,
                        (output + System.lineSeparator()).getBytes(),
                        StandardOpenOption.CREATE,
                        appendStderr ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING
                );
            } catch (IOException ignored) {
            }
        } else {
            System.err.println(output);
        }
    }

    private static Path resolvePath(String path) {
        String expanded = expandHome(path);
        Path candidate = Path.of(expanded);
        if (candidate.isAbsolute()) {
            return candidate.normalize();
        }
        return cwd.resolve(candidate).normalize();
    }

    private static void executeCd(List<String> commandArgs) {
        String target = null;
        if (commandArgs.size() > 1) {
            target = commandArgs.get(1);
        }

        if (target == null) {
            cwd = Path.of(getHomeDirectory());
            return;
        }

        Path targetPath = resolvePath(target);
        if (Files.exists(targetPath) && Files.isDirectory(targetPath)) {
            cwd = targetPath;
        } else {
            System.err.println("cd: " + target + ": No such file or directory");
        }
    }

    private static String expandHome(String path) {
        if (path == null || path.isEmpty() || path.equals("~")) {
            return getHomeDirectory();
        }
        if (path.startsWith("~/") || path.startsWith("~\\")) {
            return getHomeDirectory() + path.substring(1);
        }
        return path;
    }

    private static String getHomeDirectory() {
        String home = System.getenv("HOME");
        if (home == null || home.isBlank()) {
            home = System.getProperty("user.home");
        }
        return home;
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

    private static class Job {
        private final int jobNumber;
        private final Process process;
        private final String command;
        private String marker;

        private Job(int jobNumber, Process process, String command) {
            this(jobNumber, process, command, " ");
        }

        private Job(int jobNumber, Process process, String command, String marker) {
            this.jobNumber = jobNumber;
            this.process = process;
            this.command = command;
            this.marker = marker;
        }

        private int jobNumber() {
            return jobNumber;
        }

        private Process process() {
            return process;
        }

        private String command() {
            return command;
        }

        private String marker() {
            return marker;
        }

        private void setMarker(String marker) {
            this.marker = marker;
        }
    }
}

