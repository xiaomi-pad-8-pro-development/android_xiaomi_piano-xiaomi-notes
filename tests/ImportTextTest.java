package org.lineageos.piano;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class ImportTextTest {
    private static String read(byte[] bytes) throws IOException {
        return ImportActivity.readText(new ByteArrayInputStream(bytes));
    }

    public static void main(String[] args) throws IOException {
        String md = "# 新笔记\n\nHello 👋";
        if (!read(("\ufeff" + md).getBytes(StandardCharsets.UTF_8)).equals(md))
            throw new AssertionError("Changed Markdown");
        byte[] limit = new byte[256 * 1024];
        Arrays.fill(limit, (byte)'a');
        if (read(limit).length() != limit.length) throw new AssertionError("Limit failed");
        for (byte[] bad : new byte[][]{ {}, {0}, {(byte)0xff}, Arrays.copyOf(limit, limit.length+1) }) {
            try {
                read(bad);
                throw new AssertionError("Invalid input accepted");
            } catch (IOException expected) {}
        }
        System.out.println("Text import tests passed");
    }
}
