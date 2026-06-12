import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        // Continuous loop to handle multiple consecutive commands
        while (true) {
            System.out.print("$ ");
            System.out.flush(); // Crucial for Windows terminal synchronization

            if (!scanner.hasNextLine()) {
                break;
            }

            String input = scanner.nextLine().trim(); // Cleans up hidden '\r' carriage returns

            System.out.println(input + ": command not found");
        }

        scanner.close();
    }
}
