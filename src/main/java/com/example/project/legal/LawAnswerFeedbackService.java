package com.example.project.legal;

import java.time.LocalDate;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LawAnswerFeedbackService {
    public record Summary(long total, long helpful, long needsReview, long sourceIssues,
            long accuracyIssues, long clarityIssues, long relevanceIssues) {}

    private final LawAnswerFeedbackRepository feedback;
    private final byte[] signingKey = Base64.getDecoder().decode(com.example.project.security.DataCipher.answerFeedbackKey());

    public LawAnswerFeedbackService(LawAnswerFeedbackRepository feedback) {
        this.feedback = feedback;
    }

    /** 각 생성 답변에 짧게 유효한 일회용 평가표를 발급합니다. */
    public String issueToken() {
        String payload = Instant.now().getEpochSecond() + "." + java.util.UUID.randomUUID();
        return payload + "." + signature(payload);
    }

    @Transactional
    public synchronized boolean record(String token, String rating, String reason) {
        String tokenHash = verifiedTokenHash(token);
        LegalService.require(List.of("helpful", "review").contains(rating), "평가 항목을 확인해 주세요.");
        String selectedReason = "helpful".equals(rating) ? "none" : reason;
        LegalService.require("helpful".equals(rating)
                || List.of("source", "accuracy", "clarity", "relevance").contains(selectedReason),
                "확인할 부분을 선택해 주세요.");
        if (feedback.existsByTokenHash(tokenHash)) return false;
        var entry = new LawAnswerFeedback();
        entry.rating = rating;
        entry.reason = selectedReason;
        entry.tokenHash = tokenHash;
        feedback.saveAndFlush(entry);
        return true;
    }

    @Transactional(readOnly = true)
    public Summary recentSummary() {
        LocalDate since = LocalDate.now().minusDays(29);
        return new Summary(feedback.countByCreatedOnGreaterThanEqual(since),
                feedback.countByRatingAndCreatedOnGreaterThanEqual("helpful", since),
                feedback.countByRatingAndCreatedOnGreaterThanEqual("review", since),
                feedback.countByReasonAndCreatedOnGreaterThanEqual("source", since),
                feedback.countByReasonAndCreatedOnGreaterThanEqual("accuracy", since),
                feedback.countByReasonAndCreatedOnGreaterThanEqual("clarity", since),
                feedback.countByReasonAndCreatedOnGreaterThanEqual("relevance", since));
    }

    private String verifiedTokenHash(String token) {
        if (token == null || token.length() > 160) throw invalidToken();
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3 || !parts[2].matches("[0-9a-f]{64}")) throw invalidToken();
        long issuedAt;
        try { issuedAt = Long.parseLong(parts[0]); java.util.UUID.fromString(parts[1]); }
        catch (IllegalArgumentException malformed) { throw invalidToken(); }
        long now = Instant.now().getEpochSecond();
        if (issuedAt < now - 86400 || issuedAt > now + 30) throw invalidToken();
        String payload = parts[0] + "." + parts[1];
        if (!MessageDigest.isEqual(signature(payload).getBytes(StandardCharsets.US_ASCII),parts[2].getBytes(StandardCharsets.US_ASCII))) throw invalidToken();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.GeneralSecurityException impossible) { throw new IllegalStateException(impossible); }
    }

    private String signature(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(("legal-reading/answer-feedback/v1:" + payload).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException failure) { throw new IllegalStateException("Could not sign feedback token", failure); }
    }

    private static ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "평가 링크가 만료되었거나 올바르지 않습니다. 답변을 새로 받아 주세요.");
    }
}
