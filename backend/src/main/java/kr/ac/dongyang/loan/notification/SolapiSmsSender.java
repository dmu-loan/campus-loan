package kr.ac.dongyang.loan.notification;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * SOLAPI 단건 발송 (POST /messages/v4/send).
 *
 * <p>인증 헤더: {@code HMAC-SHA256 apiKey=…, date=…, salt=…, signature=hex(HMAC(secret, date + salt))}.
 * 문자 길이에 따라 SMS·LMS는 SOLAPI가 정합니다.
 */
@Component
public class SolapiSmsSender implements SmsSender {

  private static final String ENDPOINT = "https://api.solapi.com/messages/v4/send";

  /** SOLAPI 정상 접수 코드 */
  private static final String ACCEPTED = "2000";

  private final String apiKey;
  private final String apiSecret;
  private final String sender;
  private final JsonMapper jsonMapper;
  private final RestClient http;

  public SolapiSmsSender(
      @Value("${app.sms.api-key:}") String apiKey,
      @Value("${app.sms.api-secret:}") String apiSecret,
      @Value("${app.sms.sender:}") String sender,
      JsonMapper jsonMapper) {
    this.apiKey = apiKey.strip();
    this.apiSecret = apiSecret.strip();
    this.sender = sender.replace("-", "").strip();
    this.jsonMapper = jsonMapper;
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
    factory.setReadTimeout(Duration.ofSeconds(10));
    this.http = RestClient.builder().requestFactory(factory).build();
  }

  @Override
  public boolean enabled() {
    return !apiKey.isEmpty() && !apiSecret.isEmpty() && !sender.isEmpty();
  }

  @Override
  public String send(String to, String text) {
    Map<String, Object> body = Map.of("message", Map.of("to", to, "from", sender, "text", text));
    try {
      String response =
          http.post()
              .uri(ENDPOINT)
              .header("Authorization", authorization())
              .contentType(MediaType.APPLICATION_JSON)
              .body(jsonMapper.writeValueAsString(body))
              .retrieve()
              .body(String.class);
      return acceptedMessageId(jsonMapper.readTree(response));
    } catch (RestClientResponseException e) {
      throw new SmsSendException(e.getStatusCode().value() + " " + e.getResponseBodyAsString());
    } catch (RestClientException e) {
      throw new SmsSendException("SOLAPI 연결 실패: " + e.getMessage());
    }
  }

  /**
   * 단건 발송 응답에서 접수된 메시지 ID를 꺼냅니다.
   *
   * <p>statusCode가 2000(정상 접수)이고 messageId가 있을 때만 접수로 봅니다. 그 밖의 응답은 SENT로 기록하지 않도록 예외를 던집니다.
   */
  static String acceptedMessageId(JsonNode json) {
    String statusCode = json.path("statusCode").asString("");
    if (!ACCEPTED.equals(statusCode)) {
      throw new SmsSendException(
          "SOLAPI 접수 실패: "
              + (statusCode.isEmpty() ? "statusCode 없음" : statusCode)
              + " "
              + json.path("statusMessage").asString(""));
    }
    String messageId = json.path("messageId").asString("").strip();
    if (messageId.isEmpty()) {
      throw new SmsSendException("SOLAPI 응답에 messageId가 없습니다.");
    }
    return messageId;
  }

  String authorization() {
    String date = OffsetDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    String salt = UUID.randomUUID().toString().replace("-", "");
    return "HMAC-SHA256 apiKey="
        + apiKey
        + ", date="
        + date
        + ", salt="
        + salt
        + ", signature="
        + sign(date + salt);
  }

  private String sign(String data) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(apiSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException | InvalidKeyException e) {
      throw new IllegalStateException("SOLAPI 서명을 만들 수 없습니다.", e);
    }
  }
}
