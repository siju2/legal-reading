package com.example.project.legal;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.io.StringReader;
import java.util.Properties;

@Component
public class IntegrationSettings {
    private final Environment env;
    public IntegrationSettings(Environment env) { this.env = env; }
    public String value(String key, String fallback) { return env.getProperty(key, fallback).strip(); }
    public boolean flag(String key) { return Boolean.parseBoolean(value(key, "false")); }
    public boolean localAi() { return "local".equals(value("legal.ai.provider", "local")); }
    public boolean aiReady() { return flag("legal.ai.enabled") && (localAi() || !value("legal.ai.api-key", "").isBlank()); }
    public String localAiToken() {
        // 실행 옵션이나 환경 변수로 지정한 값이 있으면 암호화 파일보다 우선합니다.
        String token=value("legal.ai.local-token", "");
        if(!token.isBlank())return validLocalAiToken(token)?token:"";
        Path encryptedRuntime=com.example.project.security.DataCipher.keyPath().toAbsolutePath().getParent().resolve("runtime.properties.enc");
        if(Files.isRegularFile(encryptedRuntime)) {
            try {
                // 앱 실행 중 설정 파일이 갱신돼도 재시작 전까지 새 토큰을 사용할 수 있게 다시 읽습니다.
                byte[] clear=com.example.project.security.DataCipher.decryptRuntimeFile(Files.readAllBytes(encryptedRuntime));
                try {Properties settings=new Properties();settings.load(new StringReader(new String(clear,StandardCharsets.UTF_8)));token=settings.getProperty("legal.ai.local-token","").strip();}
                finally {java.util.Arrays.fill(clear,(byte)0);}
                if(!token.isBlank())return validLocalAiToken(token)?token:"";
            // 설정을 복호화할 수 없을 때는 평문 파일로 우회하지 않고 기능을 닫습니다.
            } catch(Exception invalidEncryptedSettings) { return ""; }
        }
        // 이전 설치와의 호환용 경로입니다. 새 설정은 암호화 런타임 파일을 사용합니다.
        Path runtime=Path.of(value("legal.ai.runtime-path",Path.of(System.getProperty("user.home"),"Documents","Codex","local-legal-ai").toString()));
        try { token=Files.readString(runtime.resolve("api-token.txt")).strip(); }
        catch(java.io.IOException unavailable) { return ""; }
        return validLocalAiToken(token)?token:"";
    }
    /** 브리지 인증 토큰은 충분히 길고 한 줄이어야 표준 입력으로 안전하게 전달할 수 있습니다. */
    private static boolean validLocalAiToken(String token){return token.length()>=32&&token.indexOf('\n')<0&&token.indexOf('\r')<0;}
    public int dailyLimit() { return Integer.parseInt(value("legal.ai.daily-limit", "0")); }
}
