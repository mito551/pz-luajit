package zombie;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Headless test stub of the game's GameWindow string codec (its real static init
 * pulls in LWJGL and cannot run under the test JVM). Byte-identical to the stock
 * implementation: pinned by TableWireTest.byteIdentityAt25.
 */
public class GameWindow {
    private GameWindow() {}

    public static void WriteString(ByteBuffer bb, String s) {
        if (s == null || s.isEmpty()) {
            bb.putShort((short) 0);
            return;
        }
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        bb.putShort((short) b.length);
        bb.put(b);
    }

    public static String ReadString(ByteBuffer bb) {
        short n = bb.getShort();
        if (n == 0) return "";
        byte[] b = new byte[n];
        bb.get(b);
        return new String(b, StandardCharsets.UTF_8);
    }

    public static void WriteString(DataOutputStream dos, String s) throws IOException {
        if (s == null) {
            dos.writeInt(0);
            return;
        }
        dos.writeInt(s.length());
        for (int i = 0; i < s.length(); i++) dos.writeChar(s.charAt(i));
    }

    public static String ReadString(DataInputStream dis) throws IOException {
        int len = dis.readInt();
        if (len == 0) return "";
        if (len > 65536) throw new RuntimeException("GameWindow.ReadString: string is too long, corrupted save?");
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(dis.readChar());
        return sb.toString();
    }
}
