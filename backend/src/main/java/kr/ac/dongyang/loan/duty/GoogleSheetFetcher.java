package kr.ac.dongyang.loan.duty;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** 공개 시트를 gviz CSV 주소로 읽습니다. 인증 정보는 쓰지 않습니다. */
@Component
public class GoogleSheetFetcher implements DutySheetFetcher {

  private final HttpClient client =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(4))
          .followRedirects(HttpClient.Redirect.NORMAL)
          .build();

  @Override
  public String fetchCsv(String sheetId, String tab) {
    URI uri =
        URI.create(
            "https://docs.google.com/spreadsheets/d/"
                + sheetId
                + "/gviz/tq?tqx=out:csv&headers=0&sheet="
                + URLEncoder.encode(tab, StandardCharsets.UTF_8).replace("+", "%20"));
    HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(7)).GET().build();
    try {
      HttpResponse<String> response =
          client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      String type = response.headers().firstValue("Content-Type").orElse("");
      // 비공개 시트는 로그인 페이지(HTML)로 넘어가므로 CSV인지 확인합니다.
      if (response.statusCode() != 200 || !type.startsWith("text/csv")) {
        throw new SheetUnavailableException("시트 응답 " + response.statusCode() + " " + type);
      }
      return response.body();
    } catch (IOException e) {
      throw new SheetUnavailableException("시트를 읽지 못함: " + e.getMessage());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new SheetUnavailableException("시트 읽기가 중단됨");
    }
  }
}
