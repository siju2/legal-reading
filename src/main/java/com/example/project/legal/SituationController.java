package com.example.project.legal;

/** 상황 정리 기능의 화면 요청을 처리하는 컨트롤러입니다. */
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SituationController {
    @GetMapping("/situation")
    String page() {
        return "redirect:/legal-ai";
    }
}
