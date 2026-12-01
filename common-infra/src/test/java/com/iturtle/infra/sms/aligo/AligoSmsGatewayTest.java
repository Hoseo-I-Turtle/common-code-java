package com.iturtle.infra.sms.aligo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.iturtle.core.exception.InvalidConfigurationException;
import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.SmsSendResult;
import com.iturtle.infra.sms.phone.PhoneNumberParser;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * 알리고 응답을 공통 결과로 바꾸는 규칙과 보내는 폼을 검증한다. 응답 모양은 알리고 API SPEC(apis.aligo.in/send/)을 따른다.
 */
class AligoSmsGatewayTest {

    private static final String BASE_URL = "https://aligo.test";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final SmsMessage message = SmsMessage.builder()
            .to(new PhoneNumberParser().parse("010-1234-5678", "KR"))
            .body("[데프미] 인증번호 123456")
            .build();

    private AligoSmsGateway gateway(boolean testMode) {
        return new AligoSmsGateway(new AligoSmsProperties(true, "k", "u", "0215880000", testMode, BASE_URL), builder);
    }

    @Test
    void sendsDomesticNumberAsForm() {
        AligoSmsGateway gateway = gateway(true);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("key", "k");
        form.add("user_id", "u");
        form.add("sender", "0215880000");
        form.add("receiver", "01012345678");
        form.add("msg", "[데프미] 인증번호 123456");
        form.add("msg_type", "SMS");
        form.add("testmode_yn", "Y");

        server.expect(requestTo(BASE_URL + "/send/"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(form))
                .andRespond(withSuccess("""
                        {"result_code":"1","message":"success","msg_id":"123456789","success_cnt":1,"error_cnt":0,"msg_type":"SMS"}
                        """, MediaType.TEXT_HTML)); // 알리고는 JSON 을 text/html 로 준다

        SmsSendResult result = gateway.send(message);

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.provider()).isEqualTo(SmsProvider.ALIGO);
        assertThat(result.providerMessageId()).isEqualTo("123456789");
        server.verify();
    }

    @Test
    void longBodyIsLms() {
        AligoSmsGateway gateway = gateway(false);
        SmsMessage longMessage = SmsMessage.builder().to(message.to()).body("가".repeat(46)).build(); // EUC-KR 92바이트

        server.expect(requestTo(BASE_URL + "/send/"))
                .andExpect(content().string(containsString("msg_type=LMS")))
                .andExpect(content().string(not(containsString("testmode_yn"))))
                .andRespond(withSuccess("""
                        {"result_code":1,"message":"","msg_id":1,"success_cnt":1,"error_cnt":0,"msg_type":"LMS"}
                        """, MediaType.APPLICATION_JSON));

        assertThat(gateway.send(longMessage).isAccepted()).isTrue();
    }

    @Test
    void negativeResultCodeIsRejected() {
        AligoSmsGateway gateway = gateway(false);

        server.expect(requestTo(BASE_URL + "/send/"))
                .andRespond(withSuccess("""
                        {"result_code":-101,"message":"\uc778\uc99d\uc624\ub958\uc785\ub2c8\ub2e4."}
                        """, MediaType.TEXT_HTML)); // 2026-12-01 가짜 키로 받은 실제 응답

        SmsSendResult result = gateway.send(message);

        assertThat(result.isAccepted()).isFalse();
        assertThat(result.reason()).isEqualTo(SmsFailureReason.PROVIDER_REJECTED);
        assertThat(result.reason().isFallbackSafe()).isTrue();
    }

    @Test
    void serverErrorIsUnavailable() {
        AligoSmsGateway gateway = gateway(false);

        server.expect(requestTo(BASE_URL + "/send/")).andRespond(withServerError());

        assertThat(gateway.send(message).reason()).isEqualTo(SmsFailureReason.PROVIDER_UNAVAILABLE);
    }

    @Test
    void unreadableResponseIsUnknown() {
        AligoSmsGateway gateway = gateway(false);

        server.expect(requestTo(BASE_URL + "/send/"))
                .andRespond(withSuccess("{\"message\":\"?\"}", MediaType.APPLICATION_JSON));

        assertThat(gateway.send(message).reason()).isEqualTo(SmsFailureReason.UNKNOWN);
    }

    @Test
    void missingKeyFailsAtStartup() {
        assertThatThrownBy(() -> new AligoSmsGateway(new AligoSmsProperties(true, "", "u", "02", false, null), builder))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("api-key");
    }
}
