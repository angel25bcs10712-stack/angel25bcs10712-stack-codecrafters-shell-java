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

            // If the command is exit, terminate the shell loop immediately
            if (input.equals("exit") || input.startsWith("exit ")) {
                break;
            }

            // Otherwise, handle it as an invalid command
            System.out.println(input + ": command not found");
        }

        scanner.close();
    }
}
