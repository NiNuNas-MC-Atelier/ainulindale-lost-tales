package com.ninuna.losttales;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;

import static org.junit.Assert.assertFalse;

public final class DedicatedServerIsolation {

    private static final String[] CLIENT_ONLY = {
            "net/minecraft/client/",
            "org/lwjgl/"
    };

    private static final Charset CLASS_FILE_TEXT = Charset.forName("ISO-8859-1");

    private DedicatedServerIsolation() {}

    public static void assertServerSafe(Class<?>... types) throws IOException {
        for (Class<?> type : types) {
            String constantPool = new String(readClass(type), CLASS_FILE_TEXT);
            for (String forbidden : CLIENT_ONLY) {
                assertFalse(type.getName() + " names " + forbidden,
                        constantPool.contains(forbidden));
            }
        }
    }

    private static byte[] readClass(Class<?> type) throws IOException {
        String resource = "/" + type.getName().replace('.', '/') + ".class";
        InputStream input = type.getResourceAsStream(resource);
        if (input == null) {
            throw new IOException("Missing class resource " + resource);
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) {
                    output.write(buffer, 0, read);
                }
            }
            return output.toByteArray();
        } finally {
            input.close();
        }
    }
}
