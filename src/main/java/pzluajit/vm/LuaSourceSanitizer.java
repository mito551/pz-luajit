package pzluajit.vm;

/**
 * On-demand Lua source sanitizer for stock Kahlua syntax leniencies (D14/D15):
 * Java-style numeric float suffixes ({@code 0.0f}, {@code 1F}) and Lua 5.1
 * unknown string escapes ({@code '\.'}, {@code "\T"}) rejected by LuaJIT 2.1.
 */
final class LuaSourceSanitizer {
    private LuaSourceSanitizer() {
    }

    /** Returns a sanitized copy of {@code src} matching the load error, or {@code src} unchanged. */
    static String sanitizeForError(String src, String errorMessage) {
        if (errorMessage.contains("malformed number")) {
            return src.replaceAll("(?<=\\d)[fF]\\b", "");
        }
        if (errorMessage.contains("invalid escape sequence")) {
            return stripUnknownLuaEscapes(src);
        }
        return src;
    }

    /**
     * Lua 5.1 / Kahlua silently drops the backslash on unknown escape sequences inside
     * quoted strings (e.g. {@code '\.'} -> {@code '.'}, {@code "\T"} -> {@code "T"}),
     * whereas LuaJIT 2.1 enforces Lua 5.2 strict escape validation.
     * Leaves comments, long strings {@code [[...]]}, and valid LuaJIT escapes untouched.
     */
    static String stripUnknownLuaEscapes(String src) {
        int len = src.length();
        StringBuilder out = new StringBuilder(len);
        int i = 0;
        while (i < len) {
            char c = src.charAt(i);
            // Comments: --[=[...]=] or --...\n
            if (c == '-' && i + 1 < len && src.charAt(i + 1) == '-') {
                int lb = longBracketLevel(src, i + 2);
                if (lb >= 0) {
                    int end = skipLongBracket(src, i + 2, lb);
                    out.append(src, i, end);
                    i = end;
                } else {
                    int nl = src.indexOf('\n', i + 2);
                    int end = nl < 0 ? len : nl + 1;
                    out.append(src, i, end);
                    i = end;
                }
                continue;
            }
            // Long strings: [=[...]=]
            if (c == '[') {
                int lb = longBracketLevel(src, i);
                if (lb >= 0) {
                    int end = skipLongBracket(src, i, lb);
                    out.append(src, i, end);
                    i = end;
                    continue;
                }
            }
            // Short quoted strings: '...' or "..."
            if (c == '"' || c == '\'') {
                char quote = c;
                out.append(quote);
                i++;
                while (i < len) {
                    char sc = src.charAt(i);
                    if (sc == quote) {
                        out.append(sc);
                        i++;
                        break;
                    }
                    if (sc == '\n' || sc == '\r') {
                        out.append(sc);
                        i++;
                        break;
                    }
                    if (sc == '\\' && i + 1 < len) {
                        char next = src.charAt(i + 1);
                        if (isValidLuaJitEscape(src, i + 1, next)) {
                            out.append('\\').append(next);
                            i += 2;
                        } else {
                            // Lua 5.1 drops the unknown backslash and emits the character verbatim
                            out.append(next);
                            i += 2;
                        }
                        continue;
                    }
                    out.append(sc);
                    i++;
                }
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static boolean isValidLuaJitEscape(String s, int nextIdx, char next) {
        return switch (next) {
            case 'a', 'b', 'f', 'n', 'r', 't', 'v', '\\', '"', '\'', 'z', '\n', '\r' -> true;
            case '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> true;
            case 'x' -> nextIdx + 2 < s.length()
                    && isHex(s.charAt(nextIdx + 1)) && isHex(s.charAt(nextIdx + 2));
            case 'u' -> nextIdx + 1 < s.length() && s.charAt(nextIdx + 1) == '{';
            default -> false;
        };
    }

    private static boolean isHex(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private static int longBracketLevel(String s, int pos) {
        if (pos >= s.length() || s.charAt(pos) != '[') {
            return -1;
        }
        int p = pos + 1;
        while (p < s.length() && s.charAt(p) == '=') {
            p++;
        }
        return (p < s.length() && s.charAt(p) == '[') ? (p - pos - 1) : -1;
    }

    private static int skipLongBracket(String s, int pos, int level) {
        int i = pos + level + 2; // past [===[
        int len = s.length();
        while (i < len) {
            if (s.charAt(i) == ']') {
                int p = i + 1;
                int eq = 0;
                while (eq < level && p < len && s.charAt(p) == '=') {
                    eq++;
                    p++;
                }
                if (eq == level && p < len && s.charAt(p) == ']') {
                    return p + 1;
                }
            }
            i++;
        }
        return len;
    }
}
