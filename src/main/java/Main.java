import java.io.File;
import java.io.IOException;
import java.util.*;

public class Main {

    static List<String> parse(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder cur = new StringBuilder();

        boolean inSingle = false;
        boolean inDouble = false;
        boolean escape = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            // SINGLE QUOTES: fully literal
            if (inSingle) {
                cur.append(c);
                continue;
            }

            // DOUBLE QUOTES ESCAPE RULES
            if (inDouble) {
                if (escape) {
                    if (c == '"' || c == '\\') {
                        cur.append(c);
                    } else {
                        cur.append('\\').append(c);
                    }
                    escape = false;
                    continue;
                }

                if (c == '\\') {
                    escape = true;
                    continue;
                }

                if (c == '"') {
                    inDouble = false;
                    continue;
                }

                cur.append(c);
                continue;
            }

            // OUTSIDE QUOTES

            if (escape) {
                cur.append(c);
                escape = false;
                continue;
            }

            if (c == '\\') {
                escape = true;
                continue;
            }

            if (c == '\'') {
                inSingle = true;
                continue;
            }

            if (c == '"') {
                inDouble = true;
                continue;
            }

            if (c == ' ') {
                if (cur.length() > 0) {
                    args.add(cur.toString());
                    cur.setLength(0);
                }
            } else {
                cur.append(c);
            }
        }

        if (escape) {
            cur.append('\\');
        }

        if (cur.length() > 0) {
            args.add(cur.toString());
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

            List<String> parts = parse(input);
            if (parts.isEmpty()) continue;

            String command = parts.get(0);

            if (command.equals("exit")) {
                break;
            } else if (command.equals("echo")) {
                if (parts.size() > 1) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 1; i < parts.size(); i++) {
                        if (i > 1) sb.append(" ");
                        sb.append(parts.get(i));
                    }
                    System.out.println(sb.toString());
                } else {
                    System.out.println();
                }
            } else if (command.equals("type")) {
                if (parts.size() > 1) {
                    String arg = parts.get(1);

                    if (builtins.contains(arg)) {
                        System.out.println(arg + " is a shell builtin");
                    } else {
                        String path = System.getenv("PATH");
                        String[] dirs = path.split(File.pathSeparator);
                        boolean found = false;

                        for (String dir : dirs) {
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
                if (parts.size() > 1) {
                    String arg = parts.get(1);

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
                            System.out.println("cd: " + parts.get(1) + ": No such file or directory");
                        }
                    } catch (IOException e) {
                        System.out.println("cd: " + parts.get(1) + ": No such file or directory");
                    }
                }
            } else {
                String path = System.getenv("PATH");
                String[] dirs = path.split(File.pathSeparator);

                File executable = null;

                for (String dir : dirs) {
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
                        for (String p : parts) cmd.add(p);

                        ProcessBuilder pb = new ProcessBuilder(cmd);
                        pb.inheritIO();
                        Process p = pb.start();
                        p.waitFor();
                    } catch (IOException | InterruptedException e) {
                        e.printStackTrace();
                    }
                }
            }
        }

        in.close();
    }
}