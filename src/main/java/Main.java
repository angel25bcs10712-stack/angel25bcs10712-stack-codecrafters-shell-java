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
            // Handle invalid commands
            else {
                System.out.println(input + ": command not found");
            }
        }

        scanner.close();
    }
}
