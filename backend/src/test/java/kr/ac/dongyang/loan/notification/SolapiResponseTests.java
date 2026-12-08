package kr.ac.dongyang.loan.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kr.ac.dongyang.loan.notification.SmsSender.SmsSendException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** SOLAPI 단건 발송 응답을 접수(SENT)로 볼지 판단합니다. */
class SolapiResponseTests {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Test
  void statusCode가_2000이고_messageId가_있을_때만_접수로_본다() {
    String accepted =
        """
        {"groupId":"G1","messageId":"M4V2026","statusCode":"2000",
         "statusMessage":"정상 접수(이통사로 접수 예정) ","to":"01012345678"}
        """;

    assertThat(SolapiSmsSender.acceptedMessageId(JSON.readTree(accepted))).isEqualTo("M4V2026");
  }

  @Test
  void statusCode가_없거나_다르거나_messageId가_없으면_실패로_본다() {
    String noStatus =
        """
        {"messageId":"M1"}
        """;
    String rejected =
        """
        {"messageId":"M1","statusCode":"3059","statusMessage":"변작된 발신번호"}
        """;
    String noMessageId =
        """
        {"statusCode":"2000","messageId":" "}
        """;

    assertThatThrownBy(() -> SolapiSmsSender.acceptedMessageId(JSON.readTree(noStatus)))
        .isInstanceOf(SmsSendException.class)
        .hasMessageContaining("statusCode 없음");
    assertThatThrownBy(() -> SolapiSmsSender.acceptedMessageId(JSON.readTree(rejected)))
        .isInstanceOf(SmsSendException.class)
        .hasMessageContaining("3059");
    assertThatThrownBy(() -> SolapiSmsSender.acceptedMessageId(JSON.readTree(noMessageId)))
        .isInstanceOf(SmsSendException.class)
        .hasMessageContaining("messageId");
  }
}
