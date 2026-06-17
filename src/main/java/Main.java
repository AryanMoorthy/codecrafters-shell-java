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

    static File findExecutable(String command) {
        String path = System.getenv("PATH");
        if (path == null) return null;
        String[] dirs = path.split(File.pathSeparator);
        for (String dir : dirs) {
            File f = new File(dir, command);
            if (f.exists() && f.isFile() && f.canExecute()) {
                return f;
            }
        }
        return null;
    }

    static String runBuiltinToString(List<String> cmd, Set<String> builtins, File cwd, List<Job> activeJobs) throws Exception {
        String command = cmd.get(0);
        if (command.equals("echo")) {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < cmd.size(); i++) {
                if (i > 1) sb.append(" ");
                sb.append(cmd.get(i));
            }
            sb.append("\n");
            return sb.toString();
        } else if (command.equals("pwd")) {
            return cwd.getAbsolutePath() + "\n";
        } else if (command.equals("type")) {
            String result = "";
            if (cmd.size() > 1) {
                String arg = cmd.get(1);
                if (builtins.contains(arg)) {
                    result = arg + " is a shell builtin";
                } else {
                    File f = findExecutable(arg);
                    if (f != null) {
                        result = arg + " is " + f.getAbsolutePath();
                    }
                    if (result.isEmpty()) result = arg + ": not found";
                }
            }
            return result + "\n";
        }
        return "";
    }

    static void executeSingleCommand(List<String> parts, String input, File cwd, List<Job> activeJobs, Set<String> builtins, boolean isBackground) throws Exception {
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

        if (cmd.isEmpty()) return;

        if (errFile != null) {
            File f = new File(errFile);
            if (f.getParentFile() != null) {
                f.getParentFile().mkdirs();
            }
            if (!errAppend) {
                new FileOutputStream(f).close();
            } else if (!f.exists()) {
                f.createNewFile();
            }
        }

        String command = cmd.get(0);

        if (command.equals("exit")) {
            System.exit(0);
        }

        if (builtins.contains(command)) {
            if (command.equals("jobs")) {
                for (Job j : activeJobs) {
                    if (!j.process.isAlive()) {
                        j.status = "Done";
                    }
                }
                StringBuilder sb = new StringBuilder();
                int numJobs = activeJobs.size();
                List<Job> nextJobsList = new ArrayList<>();

                for (int i = 0; i < numJobs; i++) {
                    Job j = activeJobs.get(i);
                    String marker = (i == numJobs - 1) ? "+" : ((i == numJobs - 2) ? "-" : " ");
                    String formattedStatus = String.format("%-24s", j.status);
                    String displayCmd = j.rawCmd;
                    if (j.status.equals("Done") && displayCmd.endsWith(" &")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 2);
                    }
                    sb.append("[").append(j.id).append("]").append(marker).append("  ").append(formattedStatus).append(displayCmd).append("\n");
                    if (j.process.isAlive()) {
                        nextJobsList.add(j);
                    }
                }
                activeJobs.clear();
                activeJobs.addAll(nextJobsList);
                write(sb.toString(), outFile, outAppend);
                return;
            }

            String outputData = runBuiltinToString(cmd, builtins, cwd, activeJobs);
            if (command.equals("cd") && cmd.size() > 1) {
                String arg = cmd.get(1);
                if (arg.equals("~")) arg = System.getenv("HOME");
                File target = new File(arg);
                if (!target.isAbsolute()) target = new File(cwd, arg);
                try {
                    File canon = target.getCanonicalFile();
                    if (canon.exists() && canon.isDirectory()) {
                        System.setProperty("user.dir", canon.getAbsolutePath());
                    } else {
                        write("cd: " + cmd.get(1) + ": No such file or directory\n", errFile, errAppend);
                    }
                } catch (Exception e) {
                    write("cd: " + cmd.get(1) + ": No such file or directory\n", errFile, errAppend);
                }
                return;
            }
            write(outputData, outFile, outAppend);
            return;
        }

        File exe = findExecutable(command);
        if (exe == null) {
            write(command + ": command not found\n", errFile, errAppend);
            return;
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

    static void executePipeline(List<String> leftParts, List<String> rightParts, Set<String> builtins, File cwd, List<Job> activeJobs) throws Exception {
        List<String> leftCmd = new ArrayList<>();
        for (String p : leftParts) {
            if (p.equals(">") || p.equals("1>") || p.equals(">>") || p.equals("1>>") || p.equals("2>") || p.equals("2>>")) {
                break;
            }
            leftCmd.add(p);
        }

        String rightOutFile = null;
        boolean rightOutAppend = false;
        List<String> rightCmd = new ArrayList<>();
        for (int i = 0; i < rightParts.size(); i++) {
            String p = rightParts.get(i);
            if (p.equals(">") || p.equals("1>")) {
                rightOutFile = rightParts.get(i + 1);
                rightOutAppend = false;
                i++;
            } else if (p.equals(">>") || p.equals("1>>")) {
                rightOutFile = rightParts.get(i + 1);
                rightOutAppend = true;
                i++;
            } else {
                rightCmd.add(p);
            }
        }

        boolean leftBuiltin = builtins.contains(leftCmd.get(0));
        boolean rightBuiltin = builtins.contains(rightCmd.get(0));

        if (leftBuiltin && rightBuiltin) {
            String leftOutput = runBuiltinToString(leftCmd, builtins, cwd, activeJobs);
            ByteArrayInputStream fakeIn = new ByteArrayInputStream(leftOutput.getBytes());
            InputStream originalIn = System.in;
            System.setIn(fakeIn);
            String rightOutput = runBuiltinToString(rightCmd, builtins, cwd, activeJobs);
            System.setIn(originalIn);
            write(rightOutput, rightOutFile, rightOutAppend);
            return;
        }

        if (leftBuiltin) {
            String leftOutput = runBuiltinToString(leftCmd, builtins, cwd, activeJobs);
            File rightExe = findExecutable(rightCmd.get(0));
            if (rightExe == null) {
                System.out.print(rightCmd.get(0) + ": command not found\n");
                return;
            }
            ProcessBuilder rightPb = new ProcessBuilder(rightCmd);
            rightPb.directory(rightExe.getParentFile());
            if (rightOutFile != null) {
                File out = new File(rightOutFile);
                if (out.getParentFile() != null) out.getParentFile().mkdirs();
                if (rightOutAppend) rightPb.redirectOutput(ProcessBuilder.Redirect.appendTo(out));
                else rightPb.redirectOutput(ProcessBuilder.Redirect.to(out));
            } else {
                rightPb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            }
            rightPb.redirectError(ProcessBuilder.Redirect.INHERIT);
            rightPb.redirectInput(ProcessBuilder.Redirect.PIPE);

            Process rightProc = rightPb.start();
            try (OutputStream os = rightProc.getOutputStream()) {
                os.write(leftOutput.getBytes());
                os.flush();
            }
            rightProc.waitFor();
            return;
        }

        if (rightBuiltin) {
            File leftExe = findExecutable(leftCmd.get(0));
            if (leftExe == null) {
                System.out.print(leftCmd.get(0) + ": command not found\n");
                return;
            }
            ProcessBuilder leftPb = new ProcessBuilder(leftCmd);
            leftPb.directory(leftExe.getParentFile());
            leftPb.redirectInput(ProcessBuilder.Redirect.INHERIT);
            leftPb.redirectError(ProcessBuilder.Redirect.INHERIT);
            leftPb.redirectOutput(ProcessBuilder.Redirect.PIPE);

            Process leftProc = leftPb.start();
            ByteArrayOutputStream leftBuffer = new ByteArrayOutputStream();
            try (InputStream is = leftProc.getInputStream()) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = is.read(buffer)) != -1) {
                    leftBuffer.write(buffer, 0, read);
                }
            }
            leftProc.waitFor();

            ByteArrayInputStream fakeIn = new ByteArrayInputStream(leftBuffer.toByteArray());
            InputStream originalIn = System.in;
            System.setIn(fakeIn);
            String rightOutput = runBuiltinToString(rightCmd, builtins, cwd, activeJobs);
            System.setIn(originalIn);
            write(rightOutput, rightOutFile, rightOutAppend);
            return;
        }

        File leftExe = findExecutable(leftCmd.get(0));
        File rightExe = findExecutable(rightCmd.get(0));

        if (leftExe == null || rightExe == null) {
            if (leftExe == null) System.out.print(leftCmd.get(0) + ": command not found\n");
            if (rightExe == null) System.out.print(rightCmd.get(0) + ": command not found\n");
            return;
        }

        ProcessBuilder leftPb = new ProcessBuilder(leftCmd);
        leftPb.directory(leftExe.getParentFile());

        ProcessBuilder rightPb = new ProcessBuilder(rightCmd);
        rightPb.directory(rightExe.getParentFile());

        leftPb.redirectError(ProcessBuilder.Redirect.INHERIT);

        if (rightOutFile != null) {
            File out = new File(rightOutFile);
            if (out.getParentFile() != null) {
                out.getParentFile().mkdirs();
            }
            if (rightOutAppend) {
                rightPb.redirectOutput(ProcessBuilder.Redirect.appendTo(out));
            } else {
                rightPb.redirectOutput(ProcessBuilder.Redirect.to(out));
            }
        } else {
            rightPb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        }
        rightPb.redirectError(ProcessBuilder.Redirect.INHERIT);

        List<Process> pipeline = ProcessBuilder.startPipeline(List.of(leftPb, rightPb));
        for (Process proc : pipeline) {
            proc.waitFor();
        }
    }

    public static void main(String[] args) throws Exception {
        Scanner in = new Scanner(System.in);

        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd", "jobs");
        List<Job> activeJobs = new ArrayList<>();

        while (true) {
            File cwd = new File(System.getProperty("user.dir"));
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

            int pipeIndex = -1;
            for (int i = 0; i < parts.size(); i++) {
                if (parts.get(i).equals("|")) {
                    pipeIndex = i;
                    break;
                }
            }

            if (pipeIndex != -1) {
                List<String> leftParts = parts.subList(0, pipeIndex);
                List<String> rightParts = parts.subList(pipeIndex + 1, parts.size());
                if (!leftParts.isEmpty() && !rightParts.isEmpty()) {
                    executePipeline(leftParts, rightParts, builtins, cwd, activeJobs);
                }
            } else {
                executeSingleCommand(parts, input, cwd, activeJobs, builtins, isBackground);
            }
        }
    }
}