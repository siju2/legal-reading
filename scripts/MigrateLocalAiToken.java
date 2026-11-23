import com.example.project.security.DataCipher;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Properties;

/** Moves the legacy plaintext local AI token into authenticated encrypted runtime settings. */
public final class MigrateLocalAiToken {
    private static final String TOKEN_PROPERTY = "legal.ai.local-token";
    private MigrateLocalAiToken() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Usage: MigrateLocalAiToken PLAINTEXT_TOKEN_FILE ENCRYPTED_RUNTIME_FILE");
        DataCipher.verifyKey();
        Path tokenFile = Path.of(args[0]).toAbsolutePath();
        Path runtimeFile = Path.of(args[1]).toAbsolutePath();
        if (!Files.isRegularFile(tokenFile)) throw new IllegalArgumentException("Legacy local AI token file not found");
        String token = Files.readString(tokenFile, StandardCharsets.UTF_8).strip();
        if (token.length() < 32 || token.indexOf('\n') >= 0 || token.indexOf('\r') >= 0)
            throw new IllegalStateException("Legacy local AI token is invalid");

        Properties settings = readRuntime(runtimeFile);
        String existing = settings.getProperty(TOKEN_PROPERTY, "").strip();
        if (!existing.isEmpty() && !MessageDigest.isEqual(existing.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new IllegalStateException("Encrypted runtime settings already contain a different local AI token; no files were changed");
        settings.setProperty(TOKEN_PROPERTY, token);

        byte[] clear = serialize(settings);
        byte[] encrypted = DataCipher.encryptRuntimeFile(clear);
        Arrays.fill(clear, (byte) 0);
        Path parent = runtimeFile.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "runtime-token-", ".enc.tmp");
        try {
            Files.write(temporary, encrypted, StandardOpenOption.TRUNCATE_EXISTING);
            Arrays.fill(encrypted, (byte) 0);
            Properties verified = readRuntime(temporary);
            if (!MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), verified.getProperty(TOKEN_PROPERTY, "").getBytes(StandardCharsets.UTF_8)))
                throw new IllegalStateException("Encrypted runtime verification failed; plaintext token file was kept");
            if (Files.exists(runtimeFile)) {
                String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
                Path backup = runtimeFile.resolveSibling(runtimeFile.getFileName() + ".backup-" + stamp);
                Files.copy(runtimeFile, backup, StandardCopyOption.COPY_ATTRIBUTES);
            }
            try {
                Files.move(temporary, runtimeFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, runtimeFile, StandardCopyOption.REPLACE_EXISTING);
            }
            Properties finalSettings = readRuntime(runtimeFile);
            if (!MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), finalSettings.getProperty(TOKEN_PROPERTY, "").getBytes(StandardCharsets.UTF_8)))
                throw new IllegalStateException("Final encrypted runtime verification failed; plaintext token file was kept");
            Files.delete(tokenFile);
            System.out.println("Local AI token moved to encrypted runtime settings; plaintext token file removed.");
        } finally {
            Arrays.fill(encrypted, (byte) 0);
            Files.deleteIfExists(temporary);
        }
    }

    private static Properties readRuntime(Path file) throws Exception {
        Properties result = new Properties();
        if (!Files.exists(file)) return result;
        byte[] clear = DataCipher.decryptRuntimeFile(Files.readAllBytes(file));
        try { result.load(new StringReader(new String(clear, StandardCharsets.UTF_8))); }
        finally { Arrays.fill(clear, (byte) 0); }
        return result;
    }

    private static byte[] serialize(Properties settings) throws Exception {
        try (var output = new ByteArrayOutputStream()) {
            settings.store(output, "Encrypted local runtime settings");
            return output.toByteArray();
        }
    }
}
