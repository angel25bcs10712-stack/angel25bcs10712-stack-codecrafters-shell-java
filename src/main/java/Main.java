import java.io.*;
import java.util.*;

public class Main {
    static final Set<String> BUILTINS = Set.of("echo", "exit", "type", "pwd", "cd");
    static String cwd = System.getProperty("user.dir").replace("\\", "/");

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.print("$ ");
            if (!scanner.hasNextLine()) break;
            String line = scanner.nextLine();
            if (line.trim().isEmpty()) continue;
            
            List<String> tokens = parseArgs(line);
            
            // Redirection logic
            String redirectFile = null;
            boolean append = false;
            int fd = 1;

            for (int i = 0; i < tokens.size(); i++) {
                String t = tokens.get(i);
                if (t.matches("^[12]?>>?$")) {
                    if (t.startsWith("2")) fd = 2;
                    if (t.contains(">>")) append = true;
                    redirectFile = tokens.get(i + 1);
                    tokens.remove(i); tokens.remove(i);
                    break;
                }
            }

            // Execute
            execute(tokens, redirectFile, fd, append);
        }
    }

    static void execute(List<String> tokens, String file, int fd, boolean append) throws Exception {
        PrintStream origOut = System.out, origErr = System.err;
        if (file != null) {
            FileOutputStream fos = new FileOutputStream(file, append);
            if (fd == 1) System.setOut(new PrintStream(fos));
            else System.setErr(new PrintStream(fos));
        }

        try {
            String cmd = tokens.get(0);
            if (cmd.equals("exit")) System.exit(Integer.parseInt(tokens.get(1)));
            else if (cmd.equals("echo")) System.out.println(String.join(" ", tokens.subList(1, tokens.size())));
            else if (cmd.equals("pwd")) System.out.println(cwd);
            else if (cmd.equals("cd")) {
                File d = new File(tokens.get(1).equals("~") ? System.getenv("HOME") : tokens.get(1));
                if (d.exists()) cwd = d.getAbsolutePath();
                else System.out.println("cd: " + tokens.get(1) + ": No such file or directory");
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
                    pb.inheritIO();
                    pb.start().waitFor();
                } else System.out.println(cmd + ": command not found");
            }
        } finally {
            System.setOut(origOut); System.setErr(origErr);
        }
    }

    static String findInPath(String cmd) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        for (String dir : pathEnv.split(File.pathSeparator)) {
            File f = new File(dir, cmd);
            if (f.exists() && f.isFile() && f.canExecute()) return f.getAbsolutePath();
        }
        return null;
    }

    static List<String> parseArgs(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inS = false, inD = false, esc = false;
        for (char c : input.toCharArray()) {
            if (esc) { sb.append(c); esc = false; }
            else if (c == '\\') esc = true;
            else if (c == '\'' && !inD) inS = !inS;
            else if (c == '"' && !inS) inD = !inD;
            else if (Character.isWhitespace(c) && !inS && !inD) {
                if (sb.length() > 0) { tokens.add(sb.toString()); sb.setLength(0); }
            } else sb.append(c);
        }
        if (sb.length() > 0) tokens.add(sb.toString());
        return tokens;
    }
}
