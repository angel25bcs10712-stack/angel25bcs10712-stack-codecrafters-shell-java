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
            return cmd;
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;

        String[] dirs = pathEnv.split(":");
        for (String dir : dirs) {
            if (dir == null || dir.isEmpty()) continue;
            
            String cleanDir = dir.replace("\\", "/");
            String checkPath = cleanDir.endsWith("/") ? cleanDir + cmd : cleanDir + "/" + cmd;
            
            File f = new File(checkPath);
            if (f.exists() && f.isFile() && f.canExecute()) {
                return checkPath;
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

    static class RedirectInfo {
        String stdoutFile;
        boolean stdoutAppend;
        String stderrFile;
    }

    static RedirectInfo extractRedirects(List<String> tokens, List<String> result) {
        RedirectInfo info = new RedirectInfo();
        info.stdoutFile = null;
        info.stdoutAppend = false;
        info.stderrFile = null;
        result.clear();
        
        int i = 0;
        while (i < tokens.size()) {
            String t = tokens.get(i);
            if ((t.equals(">") || t.equals("1>")) && i + 1 < tokens.size()) {
                info.stdoutFile = tokens.get(i + 1);
                info.stdoutAppend = false;
                i += 2;
            } else if ((t.equals(">>") || t.equals("1>>")) && i + 1 < tokens.size()) {
                info.stdoutFile = tokens.get(i + 1);
                info.stdoutAppend = true;
                i += 2;
            } else if (t.equals("2>") && i + 1 < tokens.size()) {
                info.stderrFile = tokens.get(i + 1);
                i += 2;
            } else {
                result.add(t);
                i++;
            }
        }
        return info;
    }

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        PrintStream origOut = System.out;
        PrintStream origErr = System.err;
        
        while (true) {
            System.setOut(origOut);
            System.setErr(origErr);
            System.out.print("$ ");
            if (!scanner.hasNextLine()) break;
            
            String input = scanner.nextLine();
            List<String> rawTokens = parseArgs(input);
            if (rawTokens.isEmpty()) continue;

            List<String> parts = new ArrayList<>();
            RedirectInfo redirectInfo = extractRedirects(rawTokens, parts);
            if (parts.isEmpty()) continue;
            
            String command = parts.get(0);
            PrintStream redirectedOut = null;
            PrintStream redirectedErr = null;

            if (redirectInfo.stdoutFile != null) {
                File targetFile = redirectInfo.stdoutFile.startsWith("/") ? new File(redirectInfo.stdoutFile) : new File(cwd, redirectInfo.stdoutFile);
                if (targetFile.getParentFile() != null) {
                    targetFile.getParentFile().mkdirs();
                }
                redirectedOut = new PrintStream(new FileOutputStream(targetFile, redirectInfo.stdoutAppend));
                System.setOut(redirectedOut);
            }

            if (redirectInfo.stderrFile != null) {
                File targetFile = redirectInfo.stderrFile.startsWith("/") ? new File(redirectInfo.stderrFile) : new File(cwd, redirectInfo.stderrFile);
                if (targetFile.getParentFile() != null) {
                    targetFile.getParentFile().mkdirs();
                }
                redirectedErr = new PrintStream(new FileOutputStream(targetFile, false));
                System.setErr(redirectedErr);
            }

            try {
                if (command.equals("exit")) {
                    int code = (parts.size() > 1) ? Integer.parseInt(parts.get(1)) : 0;
                    if (redirectedOut != null) redirectedOut.close();
                    if (redirectedErr != null) redirectedErr.close();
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
                        System.setErr(origErr);
                        System.err.println("cd: " + target + ": No such file or directory");
                        if (redirectInfo.stderrFile != null) {
                            System.setErr(redirectedErr);
                        }
                    }
                    continue;
                }
                
                String execPath = findInPath(command);
                if (execPath != null) {
                    List<String> execArgs = new ArrayList<>();
                    execArgs.add(command);
                    for (int j = 1; j < parts.size(); j++) {
                        execArgs.add(parts.get(j));
                    }

                    ProcessBuilder pb = new ProcessBuilder(execArgs);
                    pb.directory(new File(cwd));
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                    
                    if (redirectInfo.stdoutFile != null) {
                        File targetFile = redirectInfo.stdoutFile.startsWith("/") ? new File(redirectInfo.stdoutFile) : new File(cwd, redirectInfo.stdoutFile);
                        if (targetFile.getParentFile() != null) {
                            targetFile.getParentFile().mkdirs();
                        }
                        if (redirectInfo.stdoutAppend) {
                            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(targetFile));
                        } else {
                            pb.redirectOutput(targetFile);
                        }
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                    
                    if (redirectInfo.stderrFile != null) {
                        File targetFile = redirectInfo.stderrFile.startsWith("/") ? new File(redirectInfo.stderrFile) : new File(cwd, redirectInfo.stderrFile);
                        if (targetFile.getParentFile() != null) {
                            targetFile.getParentFile().mkdirs();
                        }
                        pb.redirectError(targetFile);
                    } else {
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }
                    
                    Process process = pb.start();
                    process.waitFor();
                } else {
                    System.out.println(command + ": command not found");
                }
            } catch (Exception e) {
                // Ignore runtime errors to keep loop alive
            } finally {
                if (redirectedOut != null) {
                    redirectedOut.flush();
                    redirectedOut.close();
                }
                if (redirectedErr != null) {
                    redirectedErr.flush();
                    redirectedErr.close();
                }
            }
        }
        scanner.close();
    }
}
