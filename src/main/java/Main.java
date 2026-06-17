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

    static void executeMultiStagePipeline(List<List<String>> stages, Set<String> builtins, File cwd, List<Job> activeJobs) throws Exception {
        int n = stages.size();
        List<ProcessBuilder> pbs = new ArrayList<>();
        String finalOutFile = null;
        boolean finalOutAppend = false;

        boolean allExternal = true;
        for (int i = 0; i < n; i++) {
            List<String> rawStage = stages.get(i);
            List<String> cmd = new ArrayList<>();
            for (int j = 0; j < rawStage.size(); j++) {
                String token = rawStage.get(j);
                if (i == n - 1 && (token.equals(">") || token.equals("1>"))) {
                    finalOutFile = rawStage.get(j + 1);
                    finalOutAppend = false;
                    j++;
                } else if (i == n - 1 && (token.equals(">>") || token.equals("1>>"))) {
                    finalOutFile = rawStage.get(j + 1);
                    finalOutAppend = true;
                    j++;
                } else {
                    cmd.add(token);
                }
            }

            if (builtins.contains(cmd.get(0))) {
                allExternal = false;
                pbs.add(null);
            } else {
                File exe = findExecutable(cmd.get(0));
                if (exe == null) {
                    System.out.print(cmd.get(0) + ": command not found\n");
                    return;
                }
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.directory(exe.getParentFile());
                pbs.add(pb);
            }
        }

        if (allExternal) {
            for (int i = 0; i < n; i++) {
                ProcessBuilder pb = pbs.get(i);
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                if (i == 0) {
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                }
                if (i == n - 1) {
                    if (finalOutFile != null) {
                        File out = new File(finalOutFile);
                        if (out.getParentFile() != null) out.getParentFile().mkdirs();
                        if (finalOutAppend) pb.redirectOutput(ProcessBuilder.Redirect.appendTo(out));
                        else pb.redirectOutput(ProcessBuilder.Redirect.to(out));
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                }
            }
            List<Process> pipeline = ProcessBuilder.startPipeline(pbs);
            for (Process proc : pipeline) {
                proc.waitFor();
            }
            return;
        }

        byte[] currentInput = null;

        for (int i = 0; i < n; i++) {
            List<String> rawStage = stages.get(i);
            List<String> cmd = new ArrayList<>();
            for (int j = 0; j < rawStage.size(); j++) {
                String token = rawStage.get(j);
                if (i == n - 1 && (token.equals(">") || token.equals("1>") || token.equals(">>") || token.equals("1>>"))) {
                    j++;
                } else {
                    cmd.add(token);
                }
            }

            boolean isBuiltin = builtins.contains(cmd.get(0));
            boolean isLast = (i == n - 1);

            if (isBuiltin) {
                ByteArrayInputStream bais = (currentInput != null) ? new ByteArrayInputStream(currentInput) : new ByteArrayInputStream(new byte[0]);
                InputStream originalIn = System.in;
                System.setIn(bais);
                String builtinOutput = runBuiltinToString(cmd, builtins, cwd, activeJobs);
                System.setIn(originalIn);

                if (isLast) {
                    write(builtinOutput, finalOutFile, finalOutAppend);
                    currentInput = null;
                } else {
                    currentInput = builtinOutput.getBytes();
                }
            } else {
                ProcessBuilder pb = pbs.get(i);
                if (currentInput != null) {
                    pb.redirectInput(ProcessBuilder.Redirect.PIPE);
                } else {
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                }

                if (isLast) {
                    if (finalOutFile != null) {
                        File out = new File(finalOutFile);
                        if (out.getParentFile() != null) out.getParentFile().mkdirs();
                        if (finalOutAppend) pb.redirectOutput(ProcessBuilder.Redirect.appendTo(out));
                        else pb.redirectOutput(ProcessBuilder.Redirect.to(out));
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                } else {
                    pb.redirectOutput(ProcessBuilder.Redirect.PIPE);
                }
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);

                Process proc = pb.start();

                if (currentInput != null) {
                    try (OutputStream os = proc.getOutputStream()) {
                        os.write(currentInput);
                        os.flush();
                    }
                }

                if (isLast) {
                    proc.waitFor();
                    currentInput = null;
                } else {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    try (InputStream is = proc.getInputStream()) {
                        byte[] buffer = new byte[4096];
                        int read;
                        while ((read = is.read(buffer)) != -1) {
                            baos.write(buffer, 0, read);
                        }
                    }
                    proc.waitFor();
                    currentInput = baos.toByteArray();
                }
            }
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

            List<List<String>> stages = new ArrayList<>();
            List<String> currentStage = new ArrayList<>();
            for (String part : parts) {
                if (part.equals("|")) {
                    if (!currentStage.isEmpty()) {
                        stages.add(currentStage);
                        currentStage = new ArrayList<>();
                    }
                } else {
                    currentStage.add(part);
                }
            }
            if (!currentStage.isEmpty()) {
                stages.add(currentStage);
            }

            if (stages.size() > 1) {
                executeMultiStagePipeline(stages, builtins, cwd, activeJobs);
            } else {
                executeSingleCommand(parts, input, cwd, activeJobs, builtins, isBackground);
            }
        }
    }
}