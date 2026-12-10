# common-spring-core

웹 스택과 무관한 Spring 공통 코드. `common-core` 를 포함한다.

## 규칙

- Servlet / WebFlux 등 웹 타입에 의존하지 않는다. 웹 관련 코드는 `common-spring-web` 이하에 둔다.
- Spring 의존성은 `compileOnly` 로 두어 서비스의 Spring Boot 버전을 따른다.
- MDC 를 건드리는 코드는 자신이 넣은 key 만 복원하고, 다른 코드가 넣은 값은 건드리지 않는다.

## 패키지 / 클래스

### `com.iturtle.spring.core.boot`

| 클래스 | 책임 |
|---|---|
| `BootVersion` | 실행 중인 Spring Boot 의 메이저 버전(`major()`, `isBoot3()`, `isBoot4()`)을 알려준다. Boot 가 있는 애플리케이션에서만 사용 |

### `com.iturtle.spring.core.mdc`

| 클래스 | 책임 |
|---|---|
| `MdcContext` | MDC 값을 모아 한 구간에만 반영하고, 구간이 끝나면 반영한 key 만 이전 값으로 복원한다. 웹 필터가 없는 배치 / 컨슈머 / 비동기 작업에서 사용 |

### `com.iturtle.spring.core.stereotype`

| 클래스 | 책임 |
|---|---|
| `@Facade` | 유스케이스 흐름을 조합하는 구현 클래스를 Spring 컴포넌트 스캔에 등록한다. 선택적으로 빈 이름을 지정할 수 있다. 트랜잭션 경계는 사용 서비스가 선언한다. |

### `com.iturtle.spring.core.crypto`

Spring Boot 서비스는 용도별 AES-GCM 키를 설정해 `AesGcmProviders`를 주입받는다.

```yaml
iturtle:
  crypto:
    enabled: true
    keys:
      verification:
        key: ${VERIFICATION_CRYPTO_KEY}
        key-version: 1
```

키는 32바이트를 Base64로 인코딩한 값이다. `get("verification")`으로 해당 키를 선택한다. 암호문과 함께 `keyVersion()`을 저장하고 복호화할 때 `decrypt(ciphertext, keyVersion)`에 넘긴다.
