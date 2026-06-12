import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            System.out.flush(); // Crucial for Windows terminal synchronization

            if (!scanner.hasNextLine()) {
                break;
            }

            String input = scanner.nextLine().trim(); // Cleans up hidden '\r' carriage returns
            if (input.isEmpty()) {
                continue;
            }

            // Handle 'exit' command
            if (input.equals("exit") || input.startsWith("exit ")) {
                break;
            } 
            // Handle 'echo' command
            else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            } 
            // Handle 'pwd' command
            else if (input.equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
            }
            // Handle 'type' command
            else if (input.startsWith("type ")) {
                String targetCmd = input.substring(5).trim();
                
                if (targetCmd.equals("echo") || targetCmd.equals("exit") || targetCmd.equals("type") || targetCmd.equals("pwd")) {
                    System.out.println(targetCmd + " is a shell builtin");
                } else {
                    File exeFile = findInPath(targetCmd);
                    if (exeFile != null) {
                        System.out.println(targetCmd + " is " + exeFile.getAbsolutePath());
                    } else {
                        System.out.println(targetCmd + ": not found");
                    }
                }
            }
            // Handle external programs execution
            else {
                String[] parts = input.split("\\s+");
                String commandName = parts[0];
                
                File exeFile = findInPath(commandName);
                if (exeFile != null) {
                    List<String> commandArgs = new ArrayList<>();
                    commandArgs.add(commandName);
                    commandArgs.addAll(Arrays.asList(parts).subList(1, parts.length));

                    try {
                        ProcessBuilder pb = new ProcessBuilder(commandArgs);
                        pb.inheritIO(); 
                        Process process = pb.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.out.println(commandName + ": command not found");
                    }
                } else {
                    System.out.println(input + ": command not found");
                }
            }
        }

        scanner.close();
    }

    private static File findInPath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            String[] directories = pathEnv.split(File.pathSeparator);
            for (String dir : directories) {
                File file = new File(dir, command);
                if (file.exists() && file.isFile() && file.canExecute()) {
                    return file;
                }
            }
        }
        return null;
    }
}
