package com.example.project.security;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
@Converter
public class EncryptedTextConverter implements AttributeConverter<String,String> {
    // JPA가 DB에 쓸 때는 암호화하고, 객체로 읽을 때는 같은 값의 복호화를 자동으로 호출합니다.
    @Override public String convertToDatabaseColumn(String value){return DataCipher.encryptText(value);}
    @Override public String convertToEntityAttribute(String value){return DataCipher.decryptText(value);}
}
