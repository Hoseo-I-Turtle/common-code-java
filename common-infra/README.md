# common-infra

인프라(오브젝트 스토리지, Redis, 메시지 큐, 문자 등)를 사용하는 서비스용 공통 코드. `common-core` 를 포함한다.

## 규칙

- 인프라마다 모듈을 나누지 않고 이 모듈 하나에 패키지로 나눈다 (`com.iturtle.infra.<인프라>`).
- 인프라 SDK(AWS SDK 등)는 `compileOnly` 로 두어 서비스가 쓰는 인프라의 SDK 만 직접 추가한다.
  모든 서비스가 모든 SDK 를 받지 않도록 `implementation` / `api` 로 두지 않는다.
  SDK 버전은 Spring Boot BOM 이 관리하지 않으므로 `gradle.properties` 에서 관리한다 (`awsSdkVersion`, `minioVersion`, `springCloudAwsVersion`).
- 구현을 추가할 때 자동 설정은 인프라별로 클래스를 나누고 `@ConditionalOnClass`(SDK) + `@ConditionalOnProperty`
  (`iturtle.infra.<인프라>.*`) 로 켠다. 한 클래스에 모으면 SDK 가 없는 서비스에서 클래스 로딩이 깨진다.
  서비스가 같은 타입의 빈을 직접 등록하면 그것을 쓴다(`@ConditionalOnMissingBean`).
- 서비스는 SDK 의존성 추가와 properties 설정을 둘 다 해야 한다. 하나만 하면 빈이 만들어지지 않는다.

### 스토리지

- `iturtle.infra.storage.enabled=true` 와 `type`(`s3` | `minio`)을 설정하면 `ObjectStorage` 가 등록된다.
  `type` 을 비우면 아무것도 등록되지 않는다. 설정 예시는 `StorageProperties` javadoc 참고.

  | type | 서비스가 추가할 SDK | 구현 | 필수 설정 |
  |---|---|---|---|
  | `s3` | `software.amazon.awssdk:s3` | `S3ObjectStorage` | `bucket` (region / 자격 증명은 비우면 AWS 기본 설정) |
  | `garage` | `software.amazon.awssdk:s3` | `S3ObjectStorage` | `bucket`, `endpoint`, `access-key`, `secret-key` (region 은 비우면 `garage`, path-style · 체크섬은 자동) |
  | `minio` | `io.minio:minio` | `MinioObjectStorage` | `bucket`, `endpoint`, `access-key`, `secret-key`. **새로 쓰지 않는다** (MinIO 커뮤니티 이미지 배포 중단, 나눠 올리기 미지원). MinIO 서버도 `s3` 로 붙을 수 있다 |

- `type=garage` 는 S3Client / S3Presigner 를 **빈으로 등록하지 않고** 안에서 만든다 (AWS S3 용 Spring Cloud AWS 클라이언트와 함께 쓸 수 있게).
  그래서 아래 "클라이언트 빈이 이미 있으면" 규칙은 `s3` · `minio` 에만 적용된다.
- 클라이언트(S3Client / MinioClient) 설정은 한 곳에서만 한다. 계정이 여러 개일 수 있으므로 두 설정을 합치지 않는다.
  - 클라이언트 빈이 이미 있으면(Spring Cloud AWS `spring.cloud.aws.*`, 서비스 직접 등록) 그것을 쓴다.
    이때 `iturtle.infra.storage` 에는 `enabled`, `type`, `bucket` 만 적는다. `region` / `endpoint` / `access-key` /
    `secret-key` 를 적으면 시작에 실패한다. S3Client 를 직접 등록하면 S3Presigner 도 등록한다.
  - 없으면 `iturtle.infra.storage` 설정으로 만든다. S3 자동 설정은 Spring Cloud AWS 자동 설정 다음에 실행되어
    그쪽 빈을 먼저 본다.
- `type=s3` 로 S3 호환 저장소(Garage, MinIO, Ceph 등)에 `endpoint` 를 지정해 붙을 때는 `path-style-access=true` 로 둔다.
  기본(가상 호스트 방식)은 `버킷.host` 주소를 만들어 대개 풀리지 않는다.
- `endpoint` 를 지정하면 라이브러리가 만드는 `S3Client` 는 요청 체크섬을 **API 가 요구할 때만** 보낸다 (`WHEN_REQUIRED`).
  AWS SDK 2.30 부터 기본으로 붙는 끝 체크섬(aws-chunked)을 Garage · SeaweedFS 등이 받지 못해 업로드가 실패하기 때문이다.
  `S3Client` 를 직접 등록하는 서비스는 같은 설정(`requestChecksumCalculation` / `responseChecksumValidation`)을 직접 한다.
- 검증한 S3 호환 서버 (2026-11, 서명 주소 · 서명 위조 거절 · 나눠 올리기 · `response-content-disposition` · 범위 받기):
  **Garage** 모두 지원 (`GarageObjectStorageContainerTest`). RustFS 모두 지원. SeaweedFS 는 `response-content-disposition` 을 무시한다.
  MinIO 커뮤니티판은 2025-10 부터 Docker 이미지를 배포하지 않는다.
- 필수 설정이 없거나 충돌하면 애플리케이션 시작 시 `InvalidConfigurationException`(common-core)으로 실패한다.
- 모든 실패는 `StorageException`(`BusinessException`, `C010` 502)으로 던진다. 호출한 쪽은 인프라와 무관하게 이것만 잡고,
  잡지 않으면 전역 예외 핸들러가 502 로 응답한다.
- 버킷은 미리 만들어 둔다. 구현체는 버킷을 만들지 않는다.
- 브라우저가 서버를 거치지 않고 올리고 받을 때:
  - 내려받기는 권한을 확인한 뒤 `createDownloadUrl(key, 짧은 시간, DownloadOptions)` 로 받을 이름과 `inline` / `attachment` 를 정한다.
    객체 키에는 원래 이름을 넣지 않으므로 이름은 여기서 정한다. 이미지 · PDF 외에는 `attachment` 로 만든다 (HTML · SVG 를 열면 스크립트가 돈다).
  - 올린 뒤에는 `stat` 으로 실제 크기를, `downloadRange(key, 0, 512)` 로 앞부분을 받아 실제 형식(common-core `FileTypePolicy`)을 확인한다.
    클라이언트가 알려 준 크기 · 형식을 믿지 않는다.
  - 큰 파일은 나눠 올리기: `initiateMultipartUpload` → 조각마다 `createUploadPartUrl` → 브라우저가 PUT 하고 응답 `ETag` 를 모음 →
    `completeMultipartUpload`. 마지막이 아닌 조각은 5MB 이상이다. 브라우저가 ETag 를 읽으려면 버킷 CORS 의 ExposeHeaders 에 `ETag` 를 넣는다.
    끝나지 않은 세션은 조각이 남으므로 `abortMultipartUpload` 하는 정리나 버킷 수명 주기 규칙(`AbortIncompleteMultipartUpload`)을 둔다.
  - **나눠 올리기는 `S3ObjectStorage` 만 지원한다** (`supportsMultipartUpload()`). MinIO SDK 는 조각별 서명 주소를 공개 API 로 주지 않는다.
    Garage 는 `type=garage`, 그 밖의 S3 호환 서버(MinIO 포함)는 `type=s3` + `endpoint` + `path-style-access=true` 로 쓴다.
  - `ObjectStorage` 의 v0.0.5 메서드(`createDownloadUrl(…, DownloadOptions)`, `stat`, `downloadRange`, 나눠 올리기)는 기본 구현이
    `UnsupportedOperationException` 이다. 직접 구현체를 둔 서비스도 컴파일이 깨지지 않는다.

### Redis

- 연결과 `StringRedisTemplate` 은 Spring Boot(`spring-boot-starter-data-redis`, `spring.data.redis.*`)가 만든다. 이 모듈은 연결을 만들지 않는다.
- 연결 값은 `iturtle.infra.redis.host` / `port` / `password` / `timeout` / `connect-timeout` 에 적으면 `spring.data.redis.*` 로 넘겨준다(`InfraConnectionListener`).
  비운 값은 넘기지 않고(Boot 기본 localhost:6379), 서비스가 `spring.data.redis.*` 에 직접 적은 값이 이긴다. 그 밖의 상세 설정(풀 등)은 `spring.data.redis.*` 에 적는다.
  값은 설정을 다 읽은 순간에 한 번 옮기므로, 시험의 `@DynamicPropertySource` 처럼 그 뒤에 넣는 값은 `spring.data.redis.*` 로 넣는다
  (`iturtle.infra.redis.*` 로 넣으면 조용히 localhost 로 붙는다).
- `iturtle.infra.redis.enabled=true` 이고 `StringRedisTemplate` 빈이 있으면 `RedisStore` 가 등록된다.
- `RedisStore` 의 기본 메서드는 Redis 가 응답하지 않으면 WARN 로그(`com.iturtle.error`)만 남기고 「없음」으로 답한다 (캐시처럼 없어도 되는 값).
  같은 작업의 실패는 10초에 한 번만 남기고 생략한 건수를 함께 남긴다. 스택 트레이스는 DEBUG 에서만 남긴다.
  `*OrThrow` 메서드는 `RedisUnavailableException`(`BusinessException`, `C010` 502)을 던진다. 시도 제한처럼 동시성을 지키는 값은
  실패를 「없음」으로 넘기면 제한이 풀리므로 이것을 쓰고, 부르는 쪽이 다른 길(DB 잠금 등)로 간다.
- 실패 로그와 예외 메시지의 키는 마지막 `:` 뒤(식별자 자리)를 가린다 (`auth:attempt:1234` → `auth:attempt:****`).
  그래도 접두사에 개인정보 / 비밀값을 넣지 않는다 (식별자는 마지막 자리에 두거나 `HashUtils` 로 해시).

### 메시지 큐 (SQS)

- 접속과 `SqsAsyncClient` / `SqsTemplate` / 리스너 처리는 Spring Cloud AWS(`spring-cloud-aws-starter-sqs`, `spring.cloud.aws.*`)가 맡는다.
  이 모듈은 클라이언트를 만들지 않고 발행 인터페이스, 리스너 팩토리, DLQ 읽기만 얹는다.
- 연결 값은 `iturtle.infra.message-queue.region` / `endpoint` / `access-key` / `secret-key` 에 적으면
  `spring.cloud.aws.region.static` / `sqs.endpoint` / `credentials.*` 로 넘겨준다(`InfraConnectionListener`). 비운 값은 넘기지 않는다 —
  `endpoint` 가 비면 AWS, 키가 비면 AWS SDK 기본 체인(`AWS_ACCESS_KEY_ID` · IAM 역할). 켜면 `spring.cloud.aws.sqs.queue-not-found-strategy=fail` 도
  기본으로 둔다. 서비스가 `spring.cloud.aws.*` 에 직접 적은 값이 이긴다. 시험의 `@DynamicPropertySource` 처럼 설정을 다 읽은 뒤에
  넣는 값은 이 리스너가 보지 못하므로 `spring.cloud.aws.sqs.endpoint` 같은 `spring.*` 키로 넣는다.
- `iturtle.infra.message-queue.enabled=true`, `type=sqs` 이고 `SqsAsyncClient` 빈이 있으면 등록된다. 설정 예시는 `MessageQueueProperties` javadoc.
- 큐 이름은 별칭으로 `iturtle.infra.message-queue.queues.<별칭>.name`(DLQ 를 읽으면 `.dead-letter-name` 도)에 적는다.
  환경마다 다른 이름을 코드에 적지 않는다. 적은 큐와 DLQ 가 실제로 없으면 기동에 실패한다 (발행만 하는 큐의 오타도 잡힌다).
  발행 / DLQ 읽기는 `MessageQueues.nameOf(별칭)` / `deadLetterNameOf(별칭)` 로 이름을 얻는다.
- 리스너는 `@SqsListener(value = "${iturtle.infra.message-queue.queues.<별칭>.name}", factory = SqsListenerFactory.NAME)` 로 단다. 이 팩토리는 없는 큐면 기동에 실패하고
  (기본 팩토리는 없는 큐를 조용히 만든다) 동시 처리 수를 맞춘다.
- 큐 / DLQ / redrive 정책은 앱이 만들지 않는다 (콘솔 / IaC, 로컬은 ElasticMQ 설정). 실패한 메시지를 DLQ 로 옮기는 것도
  redrive 정책대로 SQS 가 한다. 리스너가 예외를 던지면 메시지가 지워지지 않아 가시성 시간 뒤 다시 오고, `maxReceiveCount` 를 다 쓰면 DLQ 로 간다.
  다시 받으면 안 되는 큐(외부 발송 등)는 `maxReceiveCount` 를 1 로 둔다.
- DLQ 는 `SqsDeadLetterQueueClient` 로 읽기만 한다 (근사 건수 `countsOf`, 엿보기 `peek` 최대 10건).
  원래 큐로 되돌리기 / 버리기는 콘솔(Start DLQ redrive, Purge)에서 한다.
  - SQS 에는 정렬 / 건너뛰기가 없어 페이지 단위로 읽을 수 없다. 엿보기는 한 번 받기만 하고, 받는 메시지는 매번 일부만 뽑힌다.
  - 받으면 숨겨지므로 곧바로 되돌린다. 되돌리지 못하면 `dead-letter.hold-timeout`(기본 30초) 뒤 다시 보인다. 받을 때마다 수신 횟수가 오른다.
  발행 쪽도 없는 큐를 만들지 않게 하려면 `spring.cloud.aws.sqs.queue-not-found-strategy=fail`.
- 도메인 변경과 함께 반드시 나가야 하는 이벤트는 `OutboxEntity`(common-jpa)에 저장하고 릴레이가 `MessageQueuePublisher` 로 올린다.

### 문자 (SMS)

- 스타터를 쓰면 `SmsSender` 가 늘 등록된다. `iturtle.infra.sms.enabled` 기본값은 false 라 켜기 전에는 아무것도 보내지 않는다.

  | 설정 | 등록되는 것 |
  |---|---|
  | `enabled=false`(기본) | `DisabledSmsSender`. 아무것도 보내지 않고 `SMS_DISABLED` 로 건너뛴다 |
  | `enabled=true`, `test-bean=true`(기본) | `TestSmsGateway` 로만 보낸다. 로그(가린 번호 · 본문 길이)만 남기고 받은 것으로 처리한다. 실제 업체 빈은 만들지 않고 `routes` 는 무시한다 |
  | `enabled=true`, `test-bean=false` | `providers.<업체>.enabled=true` 인 업체를 `routes` 대로 보낸다. `routes` 에 적은 업체가 없으면 기동에 실패한다 |

- 서비스가 추가할 것: 번호 해석 `com.googlecode.libphonenumber:libphonenumber`, 업체 호출은 `spring-web`(RestClient), 솔라피는 RestClient 의 Jackson 변환기(웹 서비스면 있다). 설정 예시는 `SmsProperties` / `AligoSmsProperties` javadoc.
- `SmsSender.send` 는 예외를 던지지 않고 결과(`SmsSendResult`)로 돌려준다. 접수(`ACCEPTED`)는 업체가 받았다는 뜻이지 휴대폰에 닿았다는 뜻이 아니다.
- 업체 전환(`fallback-enabled`)은 앞 업체가 받지 않았음이 확실한 실패(`SmsFailureReason.isFallbackSafe`)일 때만 한다. 타임아웃처럼 받았는지 모르는 실패는 넘기지 않는다 — 같은 문자가 두 번 간다.
- 알리고(`aligo`): 국내 번호만 보낸다. 알리고에 등록한 서버 IP · 발신번호에서만 받는다. 실패도 HTTP 200 에 음수 `result_code` 로 와서 `PROVIDER_REJECTED` 로 바꾼다. 본문이 EUC-KR 90바이트를 넘으면 LMS 로 보낸다. `test-mode=true` 면 알리고가 과금 · 실제 발송만 빼고 처리한다(`testmode_yn=Y`).
- 솔라피(`solapi`): 국내 번호만 보낸다. 개인 계정으로도 API 키를 받을 수 있고 발신번호는 솔라피 콘솔에 등록한다. `POST /messages/v4/send-many/fast` 에 HMAC-SHA256 서명 헤더로 보낸다. 4xx(`errorCode`) · `failedMessageList` 는 `PROVIDER_REJECTED`. 단문 · 장문은 솔라피가 고른다. 설정은 `SolapiSmsProperties` javadoc.
- 업체는 `SmsProvider` enum 으로 정한다(설정에는 소문자 `aligo` 로 적어도 된다). 새 업체는 `SmsProvider` 에 더하고 `SmsGateway` 를 구현해 `com.iturtle.infra.sms.<업체>` 에 두고, 자동 설정의 `RealProviders` 안에 `providers.<업체>.enabled` 조건으로 등록한다.

## 테스트

- 자동 설정 / 장애 동작은 실제 서버 없이 테스트한다.
- 실제 서버 테스트(`*ContainerTest`)는 Testcontainers 로 Redis(`redis:7.4.12-alpine`), S3 호환 서버(`adobe/s3mock`),
  SQS 호환 서버(`softwaremill/elasticmq-native`)를 띄운다.
  Docker 가 없으면 건너뛰므로 `./gradlew build` 는 Docker 없이도 통과한다. 돌리려면 Docker 를 켠다.
- S3 / MinIO 구현 모두 S3Mock 으로 검증한다 (MinIO 공식 이미지는 공개 레지스트리에서 익명으로 받을 수 없다).
  S3Mock 은 서명을 검사하지 않으므로, presigned URL 의 서명과 S3 호환 서버 동작은 Garage(`dxflrs/garage`)로 따로 검증한다.

## 패키지 / 클래스

### `com.iturtle.infra.objectstorage`

| 클래스 | 책임 |
|---|---|
| `ObjectStorage` | 파일 업로드 / 다운로드 / 삭제 / 존재 확인, presigned 업로드 / 다운로드 URL 생성, 받을 이름 · 열기 방식을 정한 다운로드 URL, 객체 정보(`stat`), 범위 받기(`downloadRange`), 나눠 올리기(시작 · 조각 URL · 완료 · 취소) (인터페이스) |
| `StorageProperties` | `iturtle.infra.storage.*` 설정 (enabled, type, bucket, region, endpoint, access-key, secret-key, path-style-access) |
| `StorageType` | 구현체 종류 (`S3`, `GARAGE`, `MINIO`(새로 쓰지 않음)) |
| `StorageException` | 스토리지 요청 실패 (`BusinessException`, `CommonErrorCode.EXTERNAL_API_ERROR`). 구현체가 SDK 예외를 감싼다 |

### `com.iturtle.infra.objectstorage.dto`

| 클래스 | 책임 |
|---|---|
| `StorageUploadCommand` | 올릴 파일 (`storageKey`, `content`, `sizeBytes`, `contentType`, `originalFilename`) |
| `StorageUploadResult` | 올린 파일 정보 (`storageKey`, `originalFilename`, `contentType`, `sizeBytes`). `StorageEntity` 와 같은 필드 |
| `DownloadOptions` | 다운로드 URL 의 응답 헤더 (`filename`, `INLINE` / `ATTACHMENT`, `contentType`). `contentDispositionHeader()` 는 RFC 6266 (`filename*=UTF-8''…`), 헤더 주입 문자 제거 |
| `StorageObjectInfo` | 객체 정보 (`storageKey`, `sizeBytes`, `contentType`, `etag`, `lastModified`) |
| `MultipartUploadSession` | 시작한 나눠 올리기 (`storageKey`, `uploadId`) |
| `CompletedPart` | 올린 조각 (`partNumber` 1~10000, `etag`) |

### `com.iturtle.infra.objectstorage.s3` / `com.iturtle.infra.objectstorage.minio`

| 클래스 | 책임 |
|---|---|
| `S3ObjectStorage` | AWS SDK(`S3Client`, `S3Presigner`)로 구현. 나눠 올리기 지원 |
| `MinioObjectStorage` | MinIO SDK(`MinioClient`)로 구현. 나눠 올리기는 지원하지 않음 |

### `com.iturtle.infra.redis`

| 클래스 | 책임 |
|---|---|
| `RedisStore` | Redis 공용 창구 (get / set / setIfAbsent / multiGet / hasKey / delete(키 하나, 여러 키를 DEL 하나로), TTL 을 붙여 여러 키를 파이프라인으로 쓰는 `multiSet`(원자적이지 않음), `*OrThrow`, TTL 과 함께 원자적으로 증가하는 `incrementOrThrow`) |
| `RedisUnavailableException` | Redis 응답 없음 (`BusinessException`, `CommonErrorCode.EXTERNAL_API_ERROR`). `*OrThrow` 만 던진다 |

### `com.iturtle.infra.messagequeue`

| 클래스 | 책임 |
|---|---|
| `MessageQueuePublisher` | 메시지 발행 (`send(queue, payload[, headers])`, 인터페이스) |
| `MessageQueuePublishException` | 발행 실패 (`BusinessException`, `CommonErrorCode.EXTERNAL_API_ERROR`) |
| `MessageQueueProperties` | `iturtle.infra.message-queue.*` 설정 (enabled, type, max-concurrent-messages, queues, dead-letter) |
| `MessageQueues` | 별칭 → 큐 / DLQ 이름 (`nameOf`, `deadLetterNameOf`) |
| `MessageQueueType` | 구현체 종류 (`SQS`) |

### `com.iturtle.infra.messagequeue.sqs`

| 클래스 | 책임 |
|---|---|
| `SqsMessageQueuePublisher` | `SqsTemplate` 으로 발행 |
| `SqsListenerFactory` | 공통 리스너 팩토리 빈 이름 (`NAME`). 없는 큐는 기동 실패, 동시 처리 수 |
| `SqsDeadLetterQueueClient` | DLQ 읽기 (근사 건수 `countsOf`, 엿보기 `peek` 최대 10건) |

### `com.iturtle.infra.sms`

| 클래스 | 책임 |
|---|---|
| `SmsSender` | 문자 한 통 보내기 (포트). 예외 없이 결과를 돌려준다 |
| `SmsProvider` | 업체 종류 (`ALIGO`, `SOLAPI`, `TEST`). 라우팅 · 결과 · `StrategyRegistry` 키 |
| `SmsMessage` / `SmsSendResult` / `SmsFailureReason` | 보낼 문자, 결과, 업체와 무관한 실패 사유(`retryable`, `fallbackSafe`) |
| `SmsProperties` | `iturtle.infra.sms.*` (enabled, test-bean, allowed-countries, fallback-enabled, routes) |
| `phone.PhoneNumberParser` / `phone.PhoneNumber` | 번호를 E.164 로 정규화하고 국가를 판별. 로그에는 가린 번호만 나온다 |
| `spi.SmsGateway` / `spi.SmsCapabilities` | 업체 하나의 계약(common-core `Strategy<SmsProvider>`)과 보낼 수 있는 국가 |
| `core.RoutingSmsSender` / `core.DisabledSmsSender` | 국가별 업체 선택 · 전환 / 꺼져 있을 때 |
| `test.TestSmsGateway` | 로그만 남기는 테스트 업체 (`test-bean=true`). 보낸 것을 `sent()` 로 확인하고 `failNextWith` 로 실패시킬 수 있다 |
| `aligo.AligoSmsGateway` / `aligo.AligoSmsProperties` | 알리고 단건 발송 / `iturtle.infra.sms.providers.aligo.*` |
| `solapi.SolapiSmsGateway` / `solapi.SolapiSmsProperties` | 솔라피 단건 발송 / `iturtle.infra.sms.providers.solapi.*` |

### `com.iturtle.infra.autoconfigure` (`common-infra-starter` 에 있음)

| 클래스 | 책임 |
|---|---|
| `S3StorageAutoConfiguration` | AWS SDK 가 있고 `type=s3` 일 때 `S3ObjectStorage` 등록. S3Client 빈이 없을 때만 `S3Client` / `S3Presigner` 를 만든다. `type=garage` 면 클라이언트를 빈 없이 안에서 만들어 `S3ObjectStorage` 를 등록한다 |
| `MinioStorageAutoConfiguration` | MinIO SDK 가 있고 `type=minio` 일 때 `MinioObjectStorage` 등록. MinioClient 빈이 없을 때만 `MinioClient` 를 만든다 |
| `S3StorageConfigurations` / `MinioStorageConfigurations` | 클라이언트 빈이 있을 때(`ProvidedClient`)와 없을 때(`OwnClient`)의 설정. 이 순서로 가져온다 |
| `StoragePropertiesChecks` | 필수 설정 / 클라이언트 설정 충돌 검사 |
| `RedisStoreAutoConfiguration` | spring-data-redis 가 있고 `StringRedisTemplate` 빈이 있으며 `iturtle.infra.redis.enabled=true` 일 때 `RedisStore` 등록 (Boot 의 Redis 자동 설정 다음. Boot 3 `RedisAutoConfiguration`, Boot 4 `DataRedisAutoConfiguration`) |
| `SqsMessageQueueAutoConfiguration` | Spring Cloud AWS SQS 가 있고 `type=sqs` 일 때 리스너 팩토리 / 발행 / DLQ 읽기 / `MessageQueues`(큐 존재 확인) 등록 (Spring Cloud AWS `SqsAutoConfiguration` 다음) |
| `SmsAutoConfiguration` | `SmsSender` 등록. `enabled=false`(기본)면 `DisabledSmsSender`, `test-bean=true` 면 `TestSmsGateway` 만, `false` 면 켠 실제 업체(알리고 · 솔라피, RestClient 가 있을 때)를 등록 |
