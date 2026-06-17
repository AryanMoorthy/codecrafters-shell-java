import java.io.*;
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

            if (inSingle) {
                if (c == '\'') inSingle = false;
                else cur.append(c);
                continue;
            }

            if (inDouble) {
                if (escape) {
                    cur.append(c);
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

        if (escape) cur.append('\\');
        if (cur.length() > 0) args.add(cur.toString());

        return args;
    }

    static void write(String s, String file) throws IOException {
        if (file != null) {
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(s.getBytes());
            }
        } else {
            System.out.print(s);
        }
    }

    public static void main(String[] args) throws Exception {
        Scanner in = new Scanner(System.in);

        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd");
        File cwd = new File(System.getProperty("user.dir"));

        while (true) {
            System.out.print("$ ");

            if (!in.hasNextLine()) return;
            String input = in.nextLine();

            List<String> parts = parse(input);
            if (parts.isEmpty()) continue;

            String outFile = null;
            List<String> cmd = new ArrayList<>();

            for (int i = 0; i < parts.size(); i++) {
                String p = parts.get(i);
                if (p.equals(">") || p.equals("1>")) {
                    outFile = parts.get(i + 1);
                    i++;
                } else {
                    cmd.add(p);
                }
            }

            if (cmd.isEmpty()) continue;

            String command = cmd.get(0);

            if (command.equals("exit")) return;

            if (command.equals("echo")) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < cmd.size(); i++) {
                    if (i > 1) sb.append(" ");
                    sb.append(cmd.get(i));
                }
                sb.append("\n");
                write(sb.toString(), outFile);
                continue;
            }

            if (command.equals("pwd")) {
                write(cwd.getAbsolutePath() + "\n", outFile);
                continue;
            }

            if (command.equals("type")) {
                String result = "";
                if (cmd.size() > 1) {
                    String arg = cmd.get(1);

                    if (builtins.contains(arg)) {
                        result = arg + " is a shell builtin";
                    } else {
                        String path = System.getenv("PATH");
                        String[] dirs = path.split(File.pathSeparator);

                        for (String dir : dirs) {
                            File f = new File(dir, arg);
                            if (f.exists() && f.isFile() && f.canExecute()) {
                                result = arg + " is " + f.getAbsolutePath();
                                break;
                            }
                        }

                        if (result.isEmpty()) result = arg + ": not found";
                    }
                }
                write(result + "\n", outFile);
                continue;
            }

            if (command.equals("cd")) {
                if (cmd.size() > 1) {
                    String arg = cmd.get(1);
                    if (arg.equals("~")) arg = System.getenv("HOME");

                    File target = new File(arg);
                    if (!target.isAbsolute()) target = new File(cwd, arg);

                    try {
                        File canon = target.getCanonicalFile();
                        if (canon.exists() && canon.isDirectory()) {
                            cwd = canon;
                        } else {
                            System.out.print("cd: " + cmd.get(1) + ": No such file or directory\n");
                        }
                    } catch (Exception e) {
                        System.out.print("cd: " + cmd.get(1) + ": No such file or directory\n");
                    }
                }
                continue;
            }

            String path = System.getenv("PATH");
            String[] dirs = path.split(File.pathSeparator);

            File exe = null;
            for (String dir : dirs) {
                File f = new File(dir, command);
                if (f.exists() && f.isFile() && f.canExecute()) {
                    exe = f;
                    break;
                }
            }

            if (exe == null) {
                write(command + ": command not found\n", null);
                continue;
            }

            // Keep the short program name as Arg #0
            List<String> finalCmd = new ArrayList<>();
            finalCmd.add(command); 
            finalCmd.addAll(cmd.subList(1, cmd.size()));

            ProcessBuilder pb = new ProcessBuilder(finalCmd);
            
            // Explicitly set the directory where the binary resides 
            // so ProcessBuilder can find and run it
            pb.directory(exe.getParentFile()); 

            if (outFile != null) {
                pb.redirectOutput(new File(outFile));
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            } else {
                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            }

            Process p = pb.start();
            p.waitFor();
        }
    }
}