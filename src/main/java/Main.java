import java.util.*;
import java.io.File;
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

                if (parts.length > 1) 
                    System.out.println(parts[1]);
                else
                    System.out.println();
            }
            else if (command.equals("type")) {

                if (parts.length > 1) {

                    String arg = parts[1];

                    if (builtins.contains(arg))
                        System.out.println(arg + " is a shell builtin");

                    else {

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

                        if (!found) 
                            System.out.println(arg + ": not found");
                    }
                }
            }
            else 
                System.out.println(input + ": command not found");
        }
    }
}
