import java.util.Scanner;

import javax.swing.plaf.synth.SynthSliderUI;

public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        Scanner in = new Scanner(System.in);

       while (true) {
            System.out.print("$ ");

            String input = in.nextLine();

            if (input.equals("exit")) {
                break;
            }

            System.out.println(input + ": command not found");
        }

    }
}
