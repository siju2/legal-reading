package com.example.project.legal;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
final class LocalWebSearch {
    /** 검색이 성공했는지, 정상적으로 0건인지, 연결 자체가 실패했는지 구분합니다. */
    enum Status { RESULTS, NO_RESULTS, UNAVAILABLE }
    record Result(List<LawAssistantService.Source> sources,Status status) {}
    private final IntegrationSettings settings;
    private final ObjectMapper json;
    private final HttpClient client=HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).connectTimeout(Duration.ofSeconds(3)).build();
    LocalWebSearch(IntegrationSettings settings,ObjectMapper json){this.settings=settings;this.json=json;}

    Result search(String query) {
        try {
            // 검색 요청도 로컬 AI 브리지 인증을 거치며, 사건 노트는 이 요청에 포함하지 않습니다.
            String token=settings.localAiToken();
            if(token.isBlank())return new Result(List.of(),Status.UNAVAILABLE);
            String model=settings.value("legal.ai.local-model","legal-qwen3-8b-candidate:latest");
            // 검색어도 로컬 브리지에 보내기 전에 서버가 인증 응답을 할 수 있는지 확인합니다.
            if(!LocalAiBridgeAuth.verify(token,model,11435))return new Result(List.of(),Status.UNAVAILABLE);
            var body=json.writeValueAsString(Map.of("query",query));
            var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:11435/search")).timeout(Duration.ofSeconds(25))
                .header("Content-Type","application/json").header("X-Local-AI-Token",token).POST(HttpRequest.BodyPublishers.ofString(body)).build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()!=200||response.body().length()>32768)return new Result(List.of(),Status.UNAVAILABLE);
            var rows=json.readTree(response.body()).path("results");if(!rows.isArray())return new Result(List.of(),Status.UNAVAILABLE);var sources=new ArrayList<LawAssistantService.Source>();
            for(var row:rows) {
                String url=row.path("url").asText("");
                // 검색엔진이 돌려준 임의 사이트는 답변 근거 목록에 넣지 않습니다.
                if(!officialUrl(url))continue;
                String title=row.path("title").asText("공식 법률 자료");title=title.substring(0,Math.min(title.length(),200)).strip();
                String snippet=row.path("snippet").asText("");snippet=snippet.substring(0,Math.min(snippet.length(),1600)).strip();
                sources.add(new LawAssistantService.Source("web-search-"+(sources.size()+1),title,
                    "실시간 검색 결과 발췌(검색엔진 요약이며 원문 전체가 아닙니다):\n"+snippet,url,LocalDate.now().toString(),List.of()));
                if(sources.size()==5)break;
            }
            return new Result(List.copyOf(sources),sources.isEmpty()?Status.NO_RESULTS:Status.RESULTS);
        } catch(Exception ignored){return new Result(List.of(),Status.UNAVAILABLE);}
    }

    private static boolean officialUrl(String value) {
        return LegalService.officialUrl(value);
    }
}
