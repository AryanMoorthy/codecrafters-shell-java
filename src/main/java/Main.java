import java.io.*;
import java.util.*;

public class Main {

    static class Job {
        int id;
        long pid;
        String rawCmd;
        String status;
        Process process;

        Job(int id, long pid, String rawCmd, String status, Process process) {
            this.id = id;
            this.pid = pid;
            this.rawCmd = rawCmd;
            this.status = status;
            this.process = process;
        }
    }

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

    static void write(String s, String file, boolean append) throws IOException {
        if (file != null) {
            File f = new File(file);
            if (f.getParentFile() != null) {
                f.getParentFile().mkdirs();
            }
            try (FileOutputStream fos = new FileOutputStream(f, append)) {
                fos.write(s.getBytes());
            }
        } else {
            System.out.print(s);
        }
    }

    static List<Job> reapJobs(List<Job> activeJobs, String outFile, boolean outAppend) throws IOException {
        StringBuilder sb = new StringBuilder();
        int numJobs = activeJobs.size();
        List<Job> nextJobsList = new ArrayList<>();

        for (int i = 0; i < numJobs; i++) {
            Job j = activeJobs.get(i);
            boolean isAlive = j.process.isAlive();
            
            if (!isAlive && j.status.equals("Running")) {
                j.status = "Done";
            }

            String marker = " ";
            if (i == numJobs - 1) {
                marker = "+";
            } else if (i == numJobs - 2) {
                marker = "-";
            }

            if (j.status.equals("Done")) {
                String formattedStatus = String.format("%-24s", j.status);
                String displayCmd = j.rawCmd;
                if (displayCmd.endsWith(" &")) {
                    displayCmd = displayCmd.substring(0, displayCmd.length() - 2);
                }
                sb.append("[").append(j.id).append("]").append(marker).append("  ").append(formattedStatus).append(displayCmd).append("\n");
            }

            if (isAlive) {
                nextJobsList.add(j);
            }
        }

        if (sb.length() > 0) {
            write(sb.toString(), outFile, outAppend);
        }
        return nextJobsList;
    }

    public static void main(String[] args) throws Exception {
        Scanner in = new Scanner(System.in);

        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd", "jobs");
        File cwd = new File(System.getProperty("user.dir"));
        List<Job> activeJobs = new ArrayList<>();

        while (true) {
            activeJobs = reapJobs(activeJobs, null, false);
            System.out.print("$ ");

            if (!in.hasNextLine()) return;
            String input = in.nextLine();

            List<String> parts = parse(input);
            if (parts.isEmpty()) continue;

            boolean isBackground = false;
            String lastToken = parts.get(parts.size() - 1);
            if (lastToken.equals("&")) {
                isBackground = true;
                parts.remove(parts.size() - 1);
            } else if (lastToken.endsWith("&")) {
                isBackground = true;
                parts.set(parts.size() - 1, lastToken.substring(0, lastToken.length() - 1));
                if (parts.get(parts.size() - 1).isEmpty()) {
                    parts.remove(parts.size() - 1);
                }
            }

            if (parts.isEmpty()) continue;

            String outFile = null;
            boolean outAppend = false;
            String errFile = null;
            boolean errAppend = false;
            List<String> cmd = new ArrayList<>();

            for (int i = 0; i < parts.size(); i++) {
                String p = parts.get(i);
                if (p.equals(">") || p.equals("1>")) {
                    outFile = parts.get(i + 1);
                    outAppend = false;
                    i++;
                } else if (p.equals(">>") || p.equals("1>>")) {
                    outFile = parts.get(i + 1);
                    outAppend = true;
                    i++;
                } else if (p.equals("2>")) {
                    errFile = parts.get(i + 1);
                    errAppend = false;
                    i++;
                } else if (p.equals("2>>")) {
                    errFile = parts.get(i + 1);
                    errAppend = true;
                    i++;
                } else {
                    cmd.add(p);
                }
            }

            if (cmd.isEmpty()) continue;

            if (errFile != null) {
                File f = new File(errFile);
                if (f.getParentFile() != null) {
                    f.getParentFile().mkdirs();
                }
                if (!errAppend) {
                    new FileOutputStream(f).close();
                } else {
                    if (!f.exists()) {
                        f.createNewFile();
                    }
                }
            }

            String command = cmd.get(0);

            if (command.equals("exit")) return;

            if (command.equals("jobs")) {
                StringBuilder sb = new StringBuilder();
                int numJobs = activeJobs.size();
                List<Job> nextJobsList = new ArrayList<>();

                for (int i = 0; i < numJobs; i++) {
                    Job j = activeJobs.get(i);
                    boolean isAlive = j.process.isAlive();
                    
                    if (!isAlive && j.status.equals("Running")) {
                        j.status = "Done";
                    }

                    String marker = " ";
                    if (i == numJobs - 1) {
                        marker = "+";
                    } else if (i == numJobs - 2) {
                        marker = "-";
                    }

                    String formattedStatus = String.format("%-24s", j.status);
                    String displayCmd = j.rawCmd;
                    if (j.status.equals("Done") && displayCmd.endsWith(" &")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 2);
                    }

                    sb.append("[").append(j.id).append("]").append(marker).append("  ").append(formattedStatus).append(displayCmd).append("\n");

                    if (isAlive) {
                        nextJobsList.add(j);
                    }
                }

                activeJobs = nextJobsList;
                write(sb.toString(), outFile, outAppend);
                continue;
            }

            if (command.equals("echo")) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < cmd.size(); i++) {
                    if (i > 1) sb.append(" ");
                    sb.append(cmd.get(i));
                }
                sb.append("\n");
                write(sb.toString(), outFile, outAppend);
                continue;
            }

            if (command.equals("pwd")) {
                write(cwd.getAbsolutePath() + "\n", outFile, outAppend);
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
                write(result + "\n", outFile, outAppend);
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
                            write("cd: " + cmd.get(1) + ": No such file or directory\n", errFile, errAppend);
                        }
                    } catch (Exception e) {
                        write("cd: " + cmd.get(1) + ": No such file or directory\n", errFile, errAppend);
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
                write(command + ": command not found\n", errFile, errAppend);
                continue;
            }

            List<String> finalCmd = new ArrayList<>();
            finalCmd.add(command); 
            finalCmd.addAll(cmd.subList(1, cmd.size()));

            ProcessBuilder pb = new ProcessBuilder(finalCmd);
            pb.directory(exe.getParentFile()); 

            if (isBackground) {
                pb.redirectInput(ProcessBuilder.Redirect.PIPE);
            } else {
                pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
            }

            if (outFile != null) {
                File out = new File(outFile);
                if (out.getParentFile() != null) {
                    out.getParentFile().mkdirs();
                }
                if (outAppend) {
                    pb.redirectOutput(ProcessBuilder.Redirect.appendTo(out));
                } else {
                    pb.redirectOutput(ProcessBuilder.Redirect.to(out));
                }
            } else {
                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            }

            if (errFile != null) {
                File err = new File(errFile);
                if (err.getParentFile() != null) {
                    err.getParentFile().mkdirs();
                }
                if (errAppend) {
                    pb.redirectError(ProcessBuilder.Redirect.appendTo(err));
                } else {
                    pb.redirectError(ProcessBuilder.Redirect.to(err));
                }
            } else {
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            }

            Process p = pb.start();
            if (isBackground) {
                int nextJobId = 1;
                Set<Integer> assignedIds = new HashSet<>();
                for (Job j : activeJobs) {
                    assignedIds.add(j.id);
                }
                while (assignedIds.contains(nextJobId)) {
                    nextJobId++;
                }

                System.out.println("[" + nextJobId + "] " + p.pid());
                String backgroundCommandString = input.trim();
                if (!backgroundCommandString.endsWith("&")) {
                    backgroundCommandString += " &";
                }
                activeJobs.add(new Job(nextJobId, p.pid(), backgroundCommandString, "Running", p));
                activeJobs.sort(Comparator.comparingInt(j -> j.id));
            } else {
                p.waitFor();
            }
        }
    }
}