package com.example.project.legal;

/** AI 답변에 대한 사용자 평가 제출 요청을 처리합니다. */
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class LawAnswerFeedbackController {
    private final LawAnswerFeedbackService feedback;

    public LawAnswerFeedbackController(LawAnswerFeedbackService feedback) {
        this.feedback = feedback;
    }

    @PostMapping("/legal-ai/feedback")
    @ResponseBody
    Map<String, String> record(@RequestParam String feedbackToken, @RequestParam String rating,
            @RequestParam(defaultValue = "none") String reason, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        boolean saved = feedback.record(feedbackToken, rating, reason);
        return Map.of("status", saved ? "saved" : "already-saved");
    }

    @GetMapping("/admin/ai-quality")
    String dashboard(Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("summary", feedback.recentSummary());
        return "legal/ai-quality";
    }
}
