import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

public class Main {
    static final Set<String> BUILTINS = Set.of("echo", "exit", "type", "pwd", "cd");
    static String cwd = System.getProperty("user.dir").replace("\\", "/");

    static String findInPath(String cmd) {
        if (cmd.startsWith("/") || cmd.startsWith(".")) {
            File f = cmd.startsWith("/") ? new File(cmd) : new File(cwd, cmd);
            if (f.exists()) return f.getAbsolutePath().replace("\\", "/");
            return null;
        }

        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        
        for (String dir : pathEnv.split(":")) {
            if (dir.isEmpty()) continue;
            String cleanDir = dir.replace("\\", "/");
            File d = new File(cleanDir);
            if (d.exists() && d.isDirectory()) {
                String[] files = d.list();
                if (files != null) {
                    for (String f : files) {
                        if (f.equals(cmd)) {
                            return cleanDir.endsWith("/") ? cleanDir + cmd : cleanDir + "/" + cmd;
                        }
                    }
                }
            }
        }
        return null;
    }

    static List<String> parseArgs(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingle = false;
        boolean inDouble = false;
        boolean hasToken = false;
        int i = 0;

        while (i < input.length()) {
            char c = input.charAt(i);

            if (inSingle) {
                if (c == '\'') {
                    inSingle = false;
                } else {
                    current.append(c);
                }
            } else if (inDouble) {
                if (c == '"') {
                    inDouble = false;
                } else if (c == '\\' && i + 1 < input.length()) {
                    char next = input.charAt(i + 1);
                    if (next == '"' || next == '\\' || next == '$' || next == '`') {
                        current.append(next);
                        i++;
                    } else {
                        current.append(c);
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '\\' && i + 1 < input.length()) {
                i++;
                current.append(input.charAt(i));
                hasToken = true;
            } else if (c == '\'') {
                inSingle = true;
                hasToken = true;
            } else if (c == '"') {
                inDouble = true;
                hasToken = true;
            } else if (Character.isWhitespace(c)) {
                if (hasToken) {
                    tokens.add(current.toString());
                    current = new StringBuilder();
                    hasToken = false;
                }
            } else {
                current.append(c);
                hasToken = true;
            }
            i++;
        }
        if (hasToken) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    static List<String> extractRedirects(List<String> tokens, String[] stdoutRedirect) {
        stdoutRedirect[0] = null;
        List<String> result = new ArrayList<>();
        int i = 0;
        while (i < tokens.size()) {
            String t = tokens.get(i);
            if ((t.equals(">") || t.equals("1>")) && i + 1 < tokens.size()) {
                stdoutRedirect[0] = tokens.get(i + 1);
                i += 2;
            } else {
                result.add(t);
                i++;
            }
        }
        return result;
    }

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        PrintStream origOut = System.out;
        
        while (true) {
            System.setOut(origOut);
            System.out.print("$ ");
            if (!scanner.hasNextLine()) break;
            
            String input = scanner.nextLine();
            List<String> rawTokens = parseArgs(input);
            if (rawTokens.isEmpty()) continue;

            String[] stdoutRedirect = new String[1];
            List<String> parts = extractRedirects(rawTokens, stdoutRedirect);
            if (parts.isEmpty()) continue;
            
            String command = parts.get(0);
            PrintStream redirectedOut = null;

            if (stdoutRedirect[0] != null) {
                File targetFile = stdoutRedirect[0].startsWith("/") ? new File(stdoutRedirect[0]) : new File(cwd, stdoutRedirect[0]);
                if (targetFile.getParentFile() != null) {
                    targetFile.getParentFile().mkdirs();
                }
                redirectedOut = new PrintStream(new FileOutputStream(targetFile, false));
                System.setOut(redirectedOut);
            }

            try {
                if (command.equals("exit")) {
                    int code = (parts.size() > 1) ? Integer.parseInt(parts.get(1)) : 0;
                    if (redirectedOut != null) redirectedOut.close();
                    System.exit(code);
                }
                if (command.equals("echo")) {
                    System.out.println(String.join(" ", parts.subList(1, parts.size())));
                    continue;
                }
                if (command.equals("type")) {
                    String target = parts.size() > 1 ? parts.get(1) : "";
                    if (BUILTINS.contains(target)) {
                        System.out.println(target + " is a shell builtin");
                    } else {
                        String path = findInPath(target);
                        if (path != null) {
                            System.out.println(target + " is " + path);
                        } else {
                            System.out.println(target + ": not found");
                        }
                    }
                    continue;
                }
                if (command.equals("pwd")) {
                    System.out.println(cwd);
                    continue;
                }
                if (command.equals("cd")) {
                    String target = parts.size() > 1 ? parts.get(1) : "~";
                    if (target.equals("~")) {
                        String home = System.getenv("HOME");
                        target = (home != null) ? home : System.getProperty("user.home");
                    }
                    File dir = target.startsWith("/") ? new File(target) : new File(cwd, target);
                    try {
                        dir = dir.getCanonicalFile();
                    } catch (Exception e) {}
                    if (dir.exists() && dir.isDirectory()) {
                        cwd = dir.getAbsolutePath().replace("\\", "/");
                    } else {
                        System.out.println("cd: " + target + ": No such file or directory");
                    }
                    continue;
                }
                
                String execPath = findInPath(command);
                if (execPath != null) {
                    // Match Expected Arg #0 program name parameters perfectly
                    List<String> execArgs = new ArrayList<>();
                    execArgs.add((command.startsWith("/") || command.startsWith(".")) ? execPath : command);
                    for (int j = 1; j < parts.size(); j++) {
                        execArgs.add(parts.get(j));
                    }

                    ProcessBuilder pb = new ProcessBuilder(execArgs);
                    pb.directory(new File(cwd));
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                    pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    
                    if (stdoutRedirect[0] != null) {
                        File targetFile = stdoutRedirect[0].startsWith("/") ? new File(stdoutRedirect[0]) : new File(cwd, stdoutRedirect[0]);
                        pb.redirectOutput(targetFile);
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                    
                    Process process = pb.start();
                    process.waitFor();
                } else {
                    System.out.println(command + ": command not found");
                }
            } catch (Exception e) {
                // Prevent loop panic breaks
            } finally {
                if (redirectedOut != null) {
                    redirectedOut.flush();
                    redirectedOut.close();
                }
            }
        }
        scanner.close();
    }
}
