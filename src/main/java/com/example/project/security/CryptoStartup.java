package com.example.project.security;
/** 앱 시작 시 암호화 키 설정을 확인하는 초기화 구성입니다. */
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
public class CryptoStartup {
    @Bean ApplicationRunner verifyEncryptionKey(){return args->DataCipher.verifyKey();}
}
