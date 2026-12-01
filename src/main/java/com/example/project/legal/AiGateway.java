package com.example.project.legal;

/** AI 모델에 설명을 요청하기 위한 공통 인터페이스입니다. */
public interface AiGateway {
    String explain(String system, String context);
}
