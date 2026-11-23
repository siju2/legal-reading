package com.example.project.security;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.*;

/** DB와 HTTPS 설정을 읽기 전에 암호화된 로컬 비밀 설정을 불러옵니다. */
public class EncryptedRuntimeEnvironment implements EnvironmentPostProcessor,Ordered {
    @Override public int getOrder(){return Ordered.LOWEST_PRECEDENCE;}
    @Override public void postProcessEnvironment(ConfigurableEnvironment env,SpringApplication app){
        // 데이터베이스를 연결하기 전에 암호화된 로컬 설정을 읽어 Spring 설정값에 추가합니다.
        Path file=DataCipher.keyPath().toAbsolutePath().getParent().resolve("runtime.properties.enc");
        if(!Files.exists(file))return;
        try {
            Properties properties=new Properties();
            properties.load(new StringReader(new String(DataCipher.decryptRuntimeFile(Files.readAllBytes(file)),java.nio.charset.StandardCharsets.UTF_8)));
            Map<String,Object> values=new HashMap<>();properties.forEach((k,v)->values.put(k.toString(),v));
            var source=new MapPropertySource("encryptedLocalRuntime",values);
            // 명령행·환경 변수는 사용자가 덮어쓸 수 있도록 암호화 파일보다 높은 우선순위를 유지합니다.
            if(env.getPropertySources().contains(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))env.getPropertySources().addAfter(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,source);
            else env.getPropertySources().addLast(source);
        }catch(IOException e){throw new IllegalStateException("Encrypted runtime configuration unavailable",e);}
    }
}
