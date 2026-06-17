import java.io.File;
import java.io.IOException;
import java.util.*;

public class Main {
    static List<String> parse(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuote = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\'') {
                inQuote = !inQuote;
            } else if (c == ' ' && !inQuote) {
                if (current.length() > 0) {
                    args.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }

        if (current.length() > 0) {
            args.add(current.toString());
        }

        return args;
    }

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd");

        File cwd = new File(System.getProperty("user.dir"));

        while (true) {
            System.out.print("$ ");
            String input = in.nextLine();

            List<String> partsList = parse(input);
            if (partsList.isEmpty()) continue;

            String command = partsList.get(0);

            if (command.equals("exit")) {
                break;
            } else if (command.equals("echo")) {
                if (partsList.size() > 1) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 1; i < partsList.size(); i++) {
                        if (i > 1) sb.append(" ");
                        sb.append(partsList.get(i));
                    }
                    System.out.println(sb.toString());
                } else {
                    System.out.println();
                }
            } else if (command.equals("type")) {
                if (partsList.size() > 1) {
                    String arg = partsList.get(1);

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
                if (partsList.size() > 1) {
                    String arg = partsList.get(1);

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
                            System.out.println("cd: " + partsList.get(1) + ": No such file or directory");
                        }
                    } catch (IOException e) {
                        System.out.println("cd: " + partsList.get(1) + ": No such file or directory");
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
                        for (int i = 1; i < partsList.size(); i++) {
                            cmd.add(partsList.get(i));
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