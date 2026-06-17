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
if (c == '"' || c == '\\') cur.append(c);
else cur.append(c);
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

static File findExe(String command) {
String path = System.getenv("PATH");
String[] dirs = path.split(File.pathSeparator);

for (String dir : dirs) {
File f = new File(dir, command);
if (f.exists() && f.isFile() && f.canExecute()) {
return f;
}
}
return null;
}

public static void main(String[] args) throws Exception {
Scanner in = new Scanner(System.in);
Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd");
File cwd = new File(System.getProperty("user.dir"));

while (true) {
System.out.print("$ ");
System.out.flush();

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

String output = null;

if (command.equals("echo")) {
StringBuilder sb = new StringBuilder();
for (int i = 1; i < cmd.size(); i++) {
if (i > 1) sb.append(" ");
sb.append(cmd.get(i));
}
output = sb.toString();
}

else if (command.equals("pwd")) {
output = cwd.getAbsolutePath();
}

else if (command.equals("type")) {
if (cmd.size() > 1) {
String arg = cmd.get(1);
if (builtins.contains(arg)) {
output = arg + " is a shell builtin";
} else {
File f = findExe(arg);
if (f != null) output = arg + " is " + f.getAbsolutePath();
else output = arg + ": not found";
}
}
}

else if (command.equals("cd")) {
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
System.out.println("cd: " + cmd.get(1) + ": No such file or directory");
}
} catch (Exception e) {
System.out.println("cd: " + cmd.get(1) + ": No such file or directory");
}
}
continue;
}

else {
File exe = findExe(command);

if (exe == null) {
System.out.println(input + ": command not found");
continue;
}

List<String> finalCmd = new ArrayList<>();
finalCmd.add(exe.getAbsolutePath());
finalCmd.addAll(cmd.subList(1, cmd.size()));

ProcessBuilder pb = new ProcessBuilder(finalCmd);

if (outFile != null) {
pb.redirectOutput(new File(outFile));
pb.redirectError(ProcessBuilder.Redirect.INHERIT);
} else {
pb.redirectError(ProcessBuilder.Redirect.INHERIT);
}

try {
Process p = pb.start();
p.waitFor();
} catch (Exception e) {
e.printStackTrace();
}

continue;
}

if (outFile != null) {
try (FileOutputStream fos = new FileOutputStream(outFile)) {
fos.write(output.getBytes());
}
} else {
System.out.println(output);
}
}
}
}