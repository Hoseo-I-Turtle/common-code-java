package com.iturtle.infra.sms.phone;

/**
 * 번호를 해석하지 못했거나 유효한 번호가 아니다.
 * 이 모듈의 예외다 — 도메인 예외로 바꾸는 일은 부르는 쪽이 한다. 메시지에는 입력한 번호를 담지 않는다.
 */
public class InvalidPhoneNumberException extends RuntimeException {

    public InvalidPhoneNumberException(String message) {
        super(message);
    }

    public InvalidPhoneNumberException(String message, Throwable cause) {
        super(message, cause);
    }
}
