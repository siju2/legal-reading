package com.example.project.legal;

import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class LawAssistantController {
    private final LawAssistantService assistant;private final NotebookRepository books;private final NotebookService notebooks;private final IntegrationSettings settings;private final ChatSessionService chatSessions;private final LawAnswerFeedbackService feedback;private final NotebookPdfService pdfs;
    public LawAssistantController(LawAssistantService assistant,NotebookRepository books,NotebookService notebooks,IntegrationSettings settings,ChatSessionService chatSessions,LawAnswerFeedbackService feedback,NotebookPdfService pdfs){this.assistant=assistant;this.books=books;this.notebooks=notebooks;this.settings=settings;this.chatSessions=chatSessions;this.feedback=feedback;this.pdfs=pdfs;}
    @GetMapping("/legal-ai")
    String page(Principal user,@RequestParam(required=false) Long notebookId,@RequestParam(required=false) Long sessionId,@RequestParam(defaultValue="") String q,Model model,HttpServletResponse response){
        model.addAttribute("question",q.substring(0,Math.min(q.length(),2000)));
        if(notebookId!=null)notebooks.owned(user.getName(),notebookId);
        if(sessionId!=null&&notebookId==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        populate(user,notebookId,model,response);
        if(sessionId!=null)model.addAttribute("chatTurns",chatSessions.read(user.getName(),notebookId,sessionId).turns());
        else model.addAttribute("chatTurns",java.util.List.of());
        model.addAttribute("selectedSessionId",sessionId);return "legal/law-assistant";
    }
    @PostMapping("/legal-ai")
    String ask(Principal user,@RequestParam String question,@RequestParam(required=false) Long notebookId,@RequestParam(defaultValue="false") boolean consent,@RequestParam(defaultValue="false") boolean webSearchConsent,@RequestParam(defaultValue="deep") String mode,@RequestParam(required=false) org.springframework.web.multipart.MultipartFile[] documents,Model model,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");
        String documentText=extractDocuments(documents);
        var answer=assistant.ask(user.getName(),question,notebookId,consent,"","deep".equals(mode),webSearchConsent,documentText);
        model.addAttribute("answer",answer.generated()?answer.withFeedbackToken(feedback.issueToken()):answer);model.addAttribute("question",question);
        populate(user,notebookId,model,response);return "legal/law-assistant";
    }
    @PostMapping("/legal-ai/chat")
    @ResponseBody
    LawAssistantService.Answer chat(Principal user,@RequestParam String question,
            @RequestParam(defaultValue="") String context,@RequestParam(required=false) Long notebookId,
            @RequestParam(defaultValue="false") boolean consent,@RequestParam(defaultValue="false") boolean webSearchConsent,@RequestParam(defaultValue="deep") String mode,@RequestParam(required=false) org.springframework.web.multipart.MultipartFile[] documents,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");
        String documentText=extractDocuments(documents);
        var answer=assistant.ask(user.getName(),question,notebookId,consent,context,"deep".equals(mode),webSearchConsent,documentText);
        return answer.generated()?answer.withFeedbackToken(feedback.issueToken()):answer;
    }
    /** 최대 세 개의 문서를 한 번에 읽되, 크기와 추출 글자 수를 합산해 제한합니다. */
    private String extractDocuments(org.springframework.web.multipart.MultipartFile[] documents){
        if(documents==null)return "";
        var selected=java.util.Arrays.stream(documents).filter(file->file!=null&&!file.isEmpty()).toList();
        LegalService.require(selected.size()<=3,"PDF는 최대 3개까지 첨부할 수 있습니다.");
        long totalBytes=selected.stream().mapToLong(org.springframework.web.multipart.MultipartFile::getSize).sum();
        LegalService.require(totalBytes<=NotebookPdfService.MAX_UPLOAD,"첨부 PDF의 총 용량은 10MB 이하로 맞춰 주세요.");
        var text=new StringBuilder();
        for(int i=0;i<selected.size();i++){
            String extracted=pdfs.extractTextWithPageMarkers(selected.get(i),i+1).text();
            if(text.length()+extracted.length()>21200)
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"PDF 전체 추출 내용은 20,000자 이하만 지원합니다. 문서를 나눠 주세요.");
            if(text.length()>0)text.append('\n');
            text.append(extracted);
        }
        return text.toString();
    }
    @PostMapping("/legal-ai/sessions") @ResponseBody
    ChatSessionService.Summary saveChat(Principal user,@RequestParam long notebookId,@RequestParam(required=false) Long sessionId,
            @RequestParam String turns,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return chatSessions.save(user.getName(),notebookId,sessionId,turns);}
    @PostMapping("/legal-ai/sessions/{sessionId}/delete") @ResponseBody
    void deleteChat(Principal user,@PathVariable long sessionId,@RequestParam long notebookId,HttpServletResponse response){response.setHeader("Cache-Control","no-store");chatSessions.delete(user.getName(),notebookId,sessionId);}
    private void populate(Principal user,Long notebookId,Model model,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");model.addAttribute("notebooks",books.findTop100ByUsernameOrderByCreatedAtDesc(user.getName()));
        model.addAttribute("savedChats",notebookId==null?java.util.List.of():chatSessions.list(user.getName(),notebookId));
        model.addAttribute("chatTurns",java.util.List.of());model.addAttribute("selectedSessionId",null);
        model.addAttribute("selectedNotebookId",notebookId);model.addAttribute("localReady",settings.localAi()&&settings.aiReady());
    }
}
