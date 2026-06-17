static List<String> parse(String input) {
    List<String> args = new ArrayList<>();
    StringBuilder cur = new StringBuilder();

    boolean inSingle = false;
    boolean inDouble = false;
    boolean escape = false;

    for (int i = 0; i < input.length(); i++) {
        char c = input.charAt(i);

        // SINGLE QUOTES (literal mode)
        if (c == '\'' && !inDouble) {
            inSingle = !inSingle;
            continue;
        }

        if (inSingle) {
            cur.append(c);
            continue;
        }

        // DOUBLE QUOTES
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