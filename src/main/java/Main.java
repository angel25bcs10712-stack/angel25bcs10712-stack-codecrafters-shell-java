import java.io.File;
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

            // Handle 'exit' command
            if (input.equals("exit") || input.startsWith("exit ")) {
                break;
            } 
            // Handle 'echo' command
            else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            } 
            // Handle 'type' command
            else if (input.startsWith("type ")) {
                String targetCmd = input.substring(5).trim();
                
                if (targetCmd.equals("echo") || targetCmd.equals("exit") || targetCmd.equals("type")) {
                    System.out.println(targetCmd + " is a shell builtin");
                } else {
                    // Search for the executable in the PATH directories
                    String pathEnv = System.getenv("PATH");
                    boolean found = false;

                    if (pathEnv != null) {
                        // Split path using OS-agnostic pathSeparator (':' on Linux, ';' on Windows)
                        String[] directories = pathEnv.split(File.pathSeparator);
                        for (String dir : directories) {
                            File file = new File(dir, targetCmd);
                            if (file.exists() && file.isFile() && file.canExecute()) {
                                System.out.println(targetCmd + " is " + file.getAbsolutePath());
                                found = true;
                                break;
                            }
                        }
                    }

                    if (!found) {
                        System.out.println(targetCmd + ": not found");
                    }
                }
            }
            // Handle invalid commands
            else {
                System.out.println(input + ": command not found");
            }
        }

        scanner.close();
    }
}
