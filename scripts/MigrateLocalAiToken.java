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

/** 기존 평문 토큰을 런타임 설정의 암호화 토큰으로 안전하게 옮깁니다. */
public final class MigrateLocalAiToken {
    private static final String TOKEN_PROPERTY = "legal.ai.local-token";
    private MigrateLocalAiToken() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Usage: MigrateLocalAiToken PLAINTEXT_TOKEN_FILE ENCRYPTED_RUNTIME_FILE");
        // 키를 먼저 확인합니다. 잘못된 키로 새 설정을 만들어 기존 데이터를 덮지 않게 합니다.
        DataCipher.verifyKey();
        Path tokenFile = Path.of(args[0]).toAbsolutePath();
        Path runtimeFile = Path.of(args[1]).toAbsolutePath();
        if (!Files.isRegularFile(tokenFile)) throw new IllegalArgumentException("Legacy local AI token file not found");
        String token = Files.readString(tokenFile, StandardCharsets.UTF_8).strip();
        if (token.length() < 32 || token.indexOf('\n') >= 0 || token.indexOf('\r') >= 0)
            throw new IllegalStateException("Legacy local AI token is invalid");

        // 기존 설정을 먼저 읽고, 그 안에 다른 토큰이 있으면 충돌을 피해 중단합니다.
        Properties settings = readRuntime(runtimeFile);
        String existing = settings.getProperty(TOKEN_PROPERTY, "").strip();
        if (!existing.isEmpty() && !MessageDigest.isEqual(existing.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new IllegalStateException("Encrypted runtime settings already contain a different local AI token; no files were changed");
        settings.setProperty(TOKEN_PROPERTY, token);

        // 평문은 메모리에서만 만들고, 파일로 쓰기 전에 암호화합니다.
        byte[] clear = serialize(settings);
        byte[] encrypted = DataCipher.encryptRuntimeFile(clear);
        Arrays.fill(clear, (byte) 0);
        Path parent = runtimeFile.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "runtime-token-", ".enc.tmp");
        try {
            Files.write(temporary, encrypted, StandardOpenOption.TRUNCATE_EXISTING);
            Arrays.fill(encrypted, (byte) 0);
            // 임시 암호문을 실제로 복호화해 확인한 뒤에만 원본 설정을 교체합니다.
            Properties verified = readRuntime(temporary);
            if (!MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), verified.getProperty(TOKEN_PROPERTY, "").getBytes(StandardCharsets.UTF_8)))
                throw new IllegalStateException("Encrypted runtime verification failed; plaintext token file was kept");
            if (Files.exists(runtimeFile)) {
                // 이전 설정 파일도 암호화 상태로 백업해 되돌릴 수 있게 합니다.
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
            // 최종 파일 검증까지 통과한 다음에만 평문 토큰을 삭제합니다.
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
        // Properties는 메모리에서 파싱하고, 원본 바이트 배열은 즉시 지웁니다.
        try { result.load(new StringReader(new String(clear, StandardCharsets.UTF_8))); }
        finally { Arrays.fill(clear, (byte) 0); }
        return result;
    }

    private static byte[] serialize(Properties settings) throws Exception {
        // Java Properties 형식으로 바꿔 기존 Spring 설정을 유지합니다.
        try (var output = new ByteArrayOutputStream()) {
            settings.store(output, "Encrypted local runtime settings");
            return output.toByteArray();
        }
    }
}
