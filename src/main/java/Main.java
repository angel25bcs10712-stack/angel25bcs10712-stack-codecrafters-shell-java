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
        if (cmd.startsWith("/") || cmd.startsWith(".")) return cmd;
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;

        // Strictly respect the PATH order by iterating the array exactly as split
        String[] dirs = pathEnv.split(":");
        for (String dir : dirs) {
            File f = new File(dir, cmd);
            if (f.exists() && f.isFile() && f.canExecute()) {
                return f.getAbsolutePath();
            }
        }
        return null;
    }

    static List<String> parseArgs(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inSingle = false, inDouble = false, escaped = false;
        for (char c : input.toCharArray()) {
            if (escaped) { sb.append(c); escaped = false; }
            else if (c == '\\') escaped = true;
            else if (c == '\'' && !inDouble) inSingle = !inSingle;
            else if (c == '"' && !inSingle) inDouble = !inDouble;
            else if (Character.isWhitespace(c) && !inSingle && !inDouble) {
                if (sb.length() > 0) { tokens.add(sb.toString()); sb.setLength(0); }
            } else sb.append(c);
        }
        if (sb.length() > 0) tokens.add(sb.toString());
        return tokens;
    }

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.print("$ ");
            if (!scanner.hasNextLine()) break;
            List<String> tokens = parseArgs(scanner.nextLine());
            if (tokens.isEmpty()) continue;

            String redirectFile = null;
            for (int i = 0; i < tokens.size(); i++) {
                if (tokens.get(i).equals(">") || tokens.get(i).equals("1>")) {
                    redirectFile = tokens.get(i + 1);
                    tokens.remove(i); tokens.remove(i);
                    break;
                }
            }

            PrintStream originalOut = System.out;
            if (redirectFile != null) System.setOut(new PrintStream(new FileOutputStream(redirectFile)));

            try {
                String cmd = tokens.get(0);
                if (cmd.equals("exit")) System.exit(tokens.size() > 1 ? Integer.parseInt(tokens.get(1)) : 0);
                else if (cmd.equals("echo")) System.out.println(String.join(" ", tokens.subList(1, tokens.size())));
                else if (cmd.equals("pwd")) System.out.println(cwd);
                else if (cmd.equals("cd")) {
                    String target = tokens.get(1).equals("~") ? System.getenv("HOME") : tokens.get(1);
                    File d = new File(target);
                    if (d.exists()) cwd = d.getAbsolutePath();
                    else System.out.println("cd: " + target + ": No such file or directory");
                }
                else if (cmd.equals("type")) {
                    String t = tokens.get(1);
                    if (BUILTINS.contains(t)) System.out.println(t + " is a shell builtin");
                    else {
                        String p = findInPath(t);
                        if (p != null) System.out.println(t + " is " + p);
                        else System.out.println(t + ": not found");
                    }
                } else {
                    String p = findInPath(cmd);
                    if (p != null) {
                        ProcessBuilder pb = new ProcessBuilder(tokens);
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        pb.start().waitFor();
                    } else System.out.println(cmd + ": command not found");
                }
            } finally {
                System.setOut(originalOut);
            }
        }
    }
}
