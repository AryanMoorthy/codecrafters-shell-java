import java.io.File;
import java.io.IOException;
import java.util.*;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd");

        File cwd = new File(System.getProperty("user.dir"));

        while (true) {
            System.out.print("$ ");
            String input = in.nextLine();
            String[] parts = input.split(" ", 2);
            String command = parts[0];

            if (command.equals("exit")) {
                break;
            } else if (command.equals("echo")) {
                if (parts.length > 1) {
                    System.out.println(parts[1]);
                } else {
                    System.out.println();
                }
            } else if (command.equals("type")) {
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
            } else if (command.equals("pwd")) {
                System.out.println(cwd.getAbsolutePath());
            } else if (command.equals("cd")) {
                if (parts.length > 1) {
                    String arg = parts[1];

                    if (arg.equals("~")) {
                        arg = System.getenv("HOME");
                    }

                    File target = new File(arg);

                    if (!target.isAbsolute()) {
                        target = new File(cwd, arg);
                    }

                    try {
                        File canonical = target.getCanonicalFile();

                        if (canonical.exists() && canonical.isDirectory()) {
                            cwd = canonical;
                        } else {
                            System.out.println("cd: " + parts[1] + ": No such file or directory");
                        }
                    } catch (IOException e) {
                        System.out.println("cd: " + parts[1] + ": No such file or directory");
                    }
                }
            } else {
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
                        List<String> cmd = new ArrayList<>();
                        cmd.add(command);

                        if (parts.length > 1) {
                            cmd.addAll(Arrays.asList(parts[1].split(" ")));
                        }

                        ProcessBuilder pb = new ProcessBuilder(cmd);
                        pb.inheritIO();
                        Process process = pb.start();
                        process.waitFor();
                    } catch (IOException | InterruptedException e) {
                        e.printStackTrace();
                    }
                }
            }
        }

        in.close();
    }
}