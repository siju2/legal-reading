import com.example.project.security.DataCipher;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.StringReader;
import java.util.Properties;

/** 암호화된 설정에서 로컬 브리지 토큰 하나만 읽습니다. */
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
                // 호출하는 PowerShell 스크립트가 출력값을 변수로 받아 Python 표준 입력에 전달합니다.
                System.out.print(token);
            }
        } finally {
            java.util.Arrays.fill(clear, (byte) 0);
        }
    }
}
