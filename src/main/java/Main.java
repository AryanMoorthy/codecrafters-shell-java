import java.util.*;
import java.io.*;
import javax.swing.plaf.synth.SynthSliderUI;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner in = new Scanner(System.in);
         Set<String> builtins = Set.of("echo", "exit", "type");

        while (true) {
            System.out.print("$ ");

            String input = in.nextLine();
            String[] parts = input.split(" ", 2);
            String command = parts[0];

            if (command.equals("exit"))
                break;
            else if (command.equals("echo")) {
                if (parts.length > 1) {
                    System.out.println(parts[1]);
                } else {
                    System.out.println();
                }
            } 
            else if (command.equals("type")) {
                if (parts.length > 1) {
                    String arg = parts[1];

                    if (builtins.contains(arg)) {
                        System.out.println(arg + " is a shell builtin");
                    } else {
                        String path = System.getenv("PATH");
                        String[] directories = path.split(File.pathSeparator);
                        boolean found = false;

                        for (String dir : directories) {
                            File file = new File(dir, arg);

                            if (file.exists() && file.isFile() && file.canExecute()) {
                                System.out.println(arg + " is " + file.getAbsolutePath());
                                found = true;
                                break;
                            }
                        }

                        if (!found) {
                            System.out.println(arg + ": not found");
                        }
                    }
                }
            } 
            else {
                String path = System.getenv("PATH");
                String[] directories = path.split(File.pathSeparator);

                File executable = null;

                for (String dir : directories) {
                    File file = new File(dir, command);

                    if (file.exists() && file.isFile() && file.canExecute()) {
                        executable = file;
                        break;
                    }
                }

                if (executable == null) {
                    System.out.println(input + ": command not found");
                } else {
                    try {
                        String[] userArgs = input.split(" ");

                        String[] commandToRun = new String[userArgs.length + 1];

                        commandToRun[0] = executable.getAbsolutePath();

                        for (int i = 1; i < commandToRun.length; i++) {
                            commandToRun[i] = userArgs[i - 1];
                        }

                        ProcessBuilder pb = new ProcessBuilder(commandToRun);
                        pb.inheritIO();

                        Process process = pb.start();

                        process.waitFor();
                    } catch (IOException | InterruptedException e) {
                        e.printStackTrace();
                    }
                }
            }
        }
    }
}
