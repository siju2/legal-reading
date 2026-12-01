package com.example.project.legal;

/** 추론 모드 선택을 지원하는 AI 게이트웨이 인터페이스입니다. */
interface ReasoningAiGateway extends AiGateway {
    String explain(String system, String context, boolean deepAnalysis);
}
