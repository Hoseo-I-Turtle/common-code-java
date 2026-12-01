package com.iturtle.infra.sms.solapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.iturtle.core.exception.InvalidConfigurationException;
import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.SmsSendResult;
import com.iturtle.infra.sms.phone.PhoneNumberParser;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * 솔라피 요청 서명 · 본문과 응답 해석을 검증한다. 응답 모양은 솔라피 SDK(solapi-nodejs test/assets/fastSendResponse.json)와
 * 2026-12-01 가짜 키로 받은 실제 오류 응답을 따른다.
 */
class SolapiSmsGatewayTest {

    private static final String BASE_URL = "https://solapi.test";
    private static final String SEND = BASE_URL + "/messages/v4/send-many/fast";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final SolapiSmsGateway gateway =
            new SolapiSmsGateway(new SolapiSmsProperties(true, "NCSKEY0000000000", "secret", "0215880000", BASE_URL), builder);
    private final SmsMessage message = SmsMessage.builder()
            .to(new PhoneNumberParser().parse("010-1234-5678", "KR"))
            .body("[데프미] 인증번호 123456")
            .build();

    @Test
    void signsAndSendsDomesticNumber() {
        server.expect(requestTo(SEND))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> assertSigned(request.getHeaders().getFirst("Authorization")))
                .andExpect(jsonPath("$.messages[0].to").value("01012345678"))
                .andExpect(jsonPath("$.messages[0].from").value("0215880000"))
                .andExpect(jsonPath("$.messages[0].text").value("[데프미] 인증번호 123456"))
                .andRespond(withSuccess("""
                        {"messageList":[{"messageId":"M4V20260101000000TESTMESSAGE000","statusCode":"2000",
                          "statusMessage":"정상 접수(이통사로 접수 예정) ","customFields":{}}],
                         "failedMessageList":[],
                         "groupInfo":{"groupId":"G4V20260101000000TESTGROUP00000",
                           "count":{"total":1,"registeredFailed":0,"registeredSuccess":1}}}
                        """, MediaType.APPLICATION_JSON));

        SmsSendResult result = gateway.send(message);

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.provider()).isEqualTo(SmsProvider.SOLAPI);
        assertThat(result.providerMessageId()).isEqualTo("M4V20260101000000TESTMESSAGE000");
        server.verify();
    }

    @Test
    void failedMessageIsRejected() {
        server.expect(requestTo(SEND))
                .andRespond(withSuccess("""
                        {"failedMessageList":[{"to":"01012345678","statusCode":"1062","statusMessage":"발신번호 미등록"}],
                         "groupInfo":{"count":{"total":1,"registeredFailed":1,"registeredSuccess":0}}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(gateway.send(message).reason()).isEqualTo(SmsFailureReason.PROVIDER_REJECTED);
    }

    @Test
    void failedMessageLogHidesNumber() {
        ch.qos.logback.classic.Logger logger =
                (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(SolapiSmsGateway.class);
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender =
                new ch.qos.logback.core.read.ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        server.expect(requestTo(SEND))
                .andRespond(withSuccess("""
                        {"failedMessageList":[{"to":"01012345678","statusCode":"1062","statusMessage":"x"}]}
                        """, MediaType.APPLICATION_JSON));

        try {
            gateway.send(message);
        } finally {
            logger.detachAppender(appender);
        }

        assertThat(appender.list).extracting(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                .singleElement().asString().contains("statusCode=1062").doesNotContain("12345678");
    }

    @Test
    void invalidKeyIsRejected() {
        server.expect(requestTo(SEND))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"InvalidApiKey\",\"errorMessage\":\"apiKey가 올바르지 않습니다\"}"));

        SmsSendResult result = gateway.send(message);

        assertThat(result.reason()).isEqualTo(SmsFailureReason.PROVIDER_REJECTED);
        assertThat(result.reason().isFallbackSafe()).isTrue();
    }

    @Test
    void serverErrorIsUnavailable() {
        server.expect(requestTo(SEND)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThat(gateway.send(message).reason()).isEqualTo(SmsFailureReason.PROVIDER_UNAVAILABLE);
    }

    @Test
    void missingSecretFailsAtStartup() {
        assertThatThrownBy(() -> new SolapiSmsGateway(new SolapiSmsProperties(true, "k", "", "02", null), builder))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("api-secret");
    }

    @Test
    void signatureMatchesSdk() {
        // python: hmac.new(b"secret", b"2026-12-01T07:16:15Zsalt123", hashlib.sha256).hexdigest() — 솔라피 SDK 와 같은 계산
        assertThat(SolapiSmsGateway.sign("secret", "2026-12-01T07:16:15Zsalt123"))
                .isEqualTo("acde80b269ce74b6bcb7a44bd6d1ec822d38cf29a07fa9ffb3e6410eb00a0378");
    }

    /**
     * 서명은 hex(HMAC-SHA256(secret, date + salt)) 다. 헤더의 date · salt 로 다시 계산해 맞춰 본다.
     */
    private static void assertSigned(String authorization) {
        Matcher m = Pattern.compile(
                "HMAC-SHA256 apiKey=NCSKEY0000000000, date=(\\S+), salt=(\\w+), signature=(\\w+)").matcher(authorization);

        assertThat(m.matches()).as(authorization).isTrue();
        assertThat(m.group(1)).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z");
        assertThat(m.group(3)).isEqualTo(SolapiSmsGateway.sign("secret", m.group(1) + m.group(2)));
    }
}
