package com.example.project.legal;

import jakarta.annotation.PreDestroy;
import java.nio.file.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Spring 시작 시 로컬 AI 브리지를 필요할 때 실행하고, 이 앱이 시작한 프로세스만 종료 때 정리합니다.
 * 모델 파일을 내려받거나 학습하지는 않으며, 설치된 Python 환경과 모델을 그대로 사용합니다.
 */
@Component
@ConditionalOnProperty(name="legal.ai.auto-start",havingValue="true")
public class LocalAiLifecycle implements ApplicationRunner {
    private static final Logger log=LoggerFactory.getLogger(LocalAiLifecycle.class);
    private final IntegrationSettings settings;
    private final int port;
    private Process process;

    @Autowired
    public LocalAiLifecycle(IntegrationSettings settings) {
        this(settings,11435);
    }

    LocalAiLifecycle(IntegrationSettings settings,int port) {
        this.settings=settings;
        this.port=port;
    }

    @Override
    public synchronized void run(ApplicationArguments args) throws IOException {
        // AI 설정이 꺼져 있거나 준비되지 않았다면 웹 앱 시작을 막지 않고 자동 실행을 건너뜁니다.
        if(!settings.localAi()||!settings.aiReady())return;
        String model=settings.value("legal.ai.local-model","legal-qwen3-8b-candidate:latest");
        String token=settings.localAiToken();
        // 포트가 열려 있다는 사실만으로는 신뢰하지 않습니다. 설정이 없는 경우에는 토큰을 보내지 않고 기존 프로그램을 건드립니다.
        try(var socket=new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1",port),500);
            if(token.isBlank()) {
                log.warn("Local AI port {} is occupied, but no bridge token is configured; leaving the listener untouched.",port);
                return;
            }
            if(LocalAiBridgeAuth.verify(token,model,port)) {
                log.info("Verified the existing local AI bridge and will reuse it.");
            } else {
                log.warn("Local AI port {} is occupied by an unverified process; refusing to send it questions or credentials.",port);
            }
            return;
        } catch(IOException unavailable) {
            // Start the installed runtime below.
        }
        Path runtime=Path.of(settings.value("legal.ai.runtime-path",
            Path.of(System.getProperty("user.home"),"Documents","Codex","local-legal-ai").toString()));
        Path script=Path.of(settings.value("legal.ai.server-script","local-ai/serve.py")).toAbsolutePath();
        Path python=runtime.resolve("python-portable/python.exe");
        if(token.length()<32)throw new IOException("Local AI token unavailable. Store legal.ai.local-token in encrypted runtime.properties.enc.");
        // 실제 실행 파일이 있는지 확인합니다. 인증 토큰은 프로세스 목록에 노출될 수 있는 명령행 인자로 전달하지 않습니다.
        var requiredFiles=new ArrayList<>(List.of(python,script));
        for(Path required:requiredFiles) {
            if(!Files.isRegularFile(required))throw new IOException("Local AI runtime file missing: "+required);
        }
        var builder=new ProcessBuilder(python.toString(),script.toString(),
            "--model",model,
            "--token-stdin");
        builder.environment().put("HF_HUB_OFFLINE","1");
        builder.environment().put("TRANSFORMERS_OFFLINE","1");
        builder.environment().put("HF_HUB_DISABLE_TELEMETRY","1");
        builder.environment().put("PYTHONUTF8","1");
        builder.redirectOutput(ProcessBuilder.Redirect.appendTo(runtime.resolve("server.log").toFile()));
        builder.redirectError(ProcessBuilder.Redirect.appendTo(runtime.resolve("server.err").toFile()));
        process=builder.start();
        // 자식 Python 서버가 표준 입력에서 토큰을 한 번 읽은 뒤 입력 스트림을 닫습니다.
        try(var input=process.getOutputStream()) {
            input.write(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            input.write('\n');
        } catch(IOException failure) {
            process.destroyForcibly();
            throw new IOException("Could not pass the local AI token to its process",failure);
        }
        log.info("Starting local AI, PID {}. Model loading may take a few seconds.",process.pid());
        process.onExit().thenAccept(exited->log.info("Local AI exited with code {}.",exited.exitValue()));
    }

    @PreDestroy
    public synchronized void stop() {
        if(process!=null&&process.isAlive()) {
            // 현재 Spring 앱이 직접 띄운 프로세스에 한해서 자식까지 정리합니다. 이미 실행 중이던 서버는 여기서 건드리지 않습니다.
            var children=process.descendants().toList();
            children.forEach(ProcessHandle::destroy);
            process.destroy();
            try {
                if(!process.waitFor(10,java.util.concurrent.TimeUnit.SECONDS))process.destroyForcibly();
                children.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
            } catch(InterruptedException interrupted) {
                process.destroyForcibly();
                Thread.currentThread().interrupt();
            }
        }
    }
}
