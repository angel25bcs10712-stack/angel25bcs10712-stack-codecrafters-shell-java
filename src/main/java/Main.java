import java.io.File;
import java.util.Scanner;

public class Main {
    private static String currentWorkingDirectory = System.getProperty("user.dir");

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            if (!scanner.hasNextLine()) break;

            String input = scanner.nextLine().trim();
            if (input.isEmpty()) continue;

            String[] argsList = input.split("\\s+");
            String command = argsList[0];

            switch (command) {
                case "exit":
                    System.exit(0);
                    break;

                case "pwd":
                    System.out.println(currentWorkingDirectory);
                    break;

                case "cd":
                    handleCd(argsList);
                    break;

                default:
                    System.out.println(command + ": command not found");
                    break;
            }
        }
    }

    private static void handleCd(String[] args) {
        if (args.length < 2) {
            return;
        }

        String targetPath = args[1];
        File directory = new File(targetPath);

        if (directory.exists() && directory.isDirectory()) {
            currentWorkingDirectory = directory.getAbsolutePath();
        } else {
            System.out.println("cd: " + targetPath + ": No such file or directory");
        }
    }
}
