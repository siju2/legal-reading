import com.example.project.security.DataCipher;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.StringReader;
import java.util.Properties;

/** Reads only the local bridge token from the encrypted runtime configuration. */
public final class ReadRuntimeAiToken {
    private ReadRuntimeAiToken() {}
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Usage: ReadRuntimeAiToken ENCRYPTED_RUNTIME_FILE");
        byte[] clear = DataCipher.decryptRuntimeFile(Files.readAllBytes(Path.of(args[0])));
        try {
            Properties properties = new Properties();
            properties.load(new StringReader(new String(clear, StandardCharsets.UTF_8)));
            String token = properties.getProperty("legal.ai.local-token", "").strip();
            if (!token.isBlank()) {
                if (token.length() < 32) throw new IllegalStateException("Encrypted runtime configuration has an invalid local AI token");
                System.out.print(token);
            }
        } finally {
            java.util.Arrays.fill(clear, (byte) 0);
        }
    }
}
