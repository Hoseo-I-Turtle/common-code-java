# common-jpa

JPA 를 사용하는 서비스용 공통 코드. `common-core` 를 포함한다.

## 규칙

- DB 를 사용하는 서비스만 의존하므로, 웹이나 JPA 와 무관한 코드는 두지 않는다.
- Jakarta Persistence / Spring Data JPA 는 `compileOnly` 로 두어 서비스의 버전을 따른다.
  서비스에 `spring-boot-starter-data-jpa` 가 있어야 한다.
- 엔티티는 필요한 기록 수준에 맞는 상위 클래스 하나를 상속한다. 값은 JPA Auditing 이 채우므로 직접 설정하지 않는다.
  ```
  CreatedAtEntity                 createdAt                  ← 수정 없는 기록성 데이터(로그, 이력)
   ├ StorageEntity                + 파일 정보, createdBy      ← 오브젝트 스토리지 업로드 기록
   │  └ PolymorphicStorageEntity  + targetType, targetId
   ├ OutboxEntity<EVENT_TYPE, EVENT_ID>  + eventId, eventType, payload, status, attempts, publishedAt  ← transactional outbox
   │  └ PolymorphicOutboxEntity<EVENT_TYPE, AGGREGATE_TYPE, EVENT_ID>  + aggregateType, aggregateId
   ├ InboxEntity<EVENT_TYPE, MESSAGE_ID> + messageId, eventType, payload, status, attempts, processedAt ← 중복 처리 방지 inbox
   ├ JobEntity<JOB_STATUS>        + status, startedAt, finishedAt                               ← 여러 단계를 거치는 작업
   │  └ RetryableJobEntity        + attempts, nextRunAt, lastError (status = RetryableJobStatus) ← 실패하면 간격을 두고 다시 시도하는 작업
   ├ JwtRefreshTokenEntity<SUBJECT_ID, REVOKE_REASON>  + subject, familyId, jti, previousJti, tokenHash, expiresAt, revoked*  ← refresh 토큰 로테이션
   └ TimeEntity                   + updatedAt
      ├ StorageTimeEntity         + 파일 정보                 ← 업로드 기록. 감사자 · 대상은 사용처가 정한다
      ├ SoftDeleteTimeEntity      + deletedAt
      │  └ SoftDeleteStorageEntity + 파일 정보                ← 지우지 않고 남기는 업로드 기록
      └ AuditEntity               + createdBy, updatedBy
         └ SoftDeleteAuditEntity  + deletedAt, deletedBy
  ```
- 업로드 기록이 여러 종류의 대상에 붙으면 `PolymorphicStorageEntity<TARGET_TYPE>` 를 상속한다 (Outbox / Inbox 의 eventType, aggregateType 도 같다). `TARGET_TYPE` 은 enum 이나 String 이며
  어느 쪽이든 문자열(enum 은 이름)로 저장한다 (Hibernate `@JdbcTypeCode`). FK 가 없으므로 대상이 삭제되어도 남은 행은 서비스가 정리하고,
  `(target_type, target_id)` 인덱스는 자식 엔티티의 `@Table` 에 선언한다.
- Outbox / Inbox 는 진행 상황을 `OutboxStatus` / `InboxStatus`(문자열 저장)와 `markPublished()` / `markProcessed()` /
  `markFailed()` 로 바꾼다. Inbox 는 `messageId` 가 unique 라 같은 메시지를 다시 저장하면 실패한다. 재시도 횟수 / 간격,
  릴레이 폴링과 잠금, 끝난 행 정리, `(status, created_at)` 인덱스는 서비스가 정한다.
  aggregate 는 보통 payload 에 있으므로 `OutboxEntity` 로 충분하다. 메시지 키로 같은 aggregate 순서를 보장하거나
  Debezium Outbox Event Router 를 쓰는 등 컬럼으로 읽어야 할 때만 `PolymorphicOutboxEntity` 를 쓴다.
- Job 은 `markRunning(status)` / `markFinished(status)` 로 진행 상황을 바꾸며, 처음 진행할 때 `startedAt`, 끝날 때
  `finishedAt` 을 기록한다. 단계 구성, 실패 / 재시도, 작업 인자는 자식 엔티티가 정한다.
- 외부 서비스 호출처럼 DB 트랜잭션에 묶을 수 없는 일은 `RetryableJobEntity` 를 상속한 행을 **도메인 변경과 같은 트랜잭션에서** 남기고
  주기 작업이 꺼내 실행한다 (커밋되면 반드시 실행, 롤백되면 실행 안 됨 = transactional outbox 와 같은 보장).
  `start()` → `succeed()` / `fail(error, BackoffPolicy)`. 실패하면 시도 횟수가 남은 동안 `PENDING` + `nextRunAt`, 다 쓰면 `FAILED`.
  사람이 다시 시도하면 `retryNow(now)`(횟수 초기화), 실행 중 멈춘 행은 `requeue(now)`. 꺼낼 때는 `SKIP LOCKED` 로 잠근다 (javadoc 예시).
  `lastError` 는 1000자로 자르며, 외부 응답 본문처럼 비밀값이 섞일 수 있는 값을 그대로 넣지 않는다.
- Outbox 는 `markFailed(error, BackoffPolicy)` 로 재시도할 수 있다. 시도 횟수가 남으면 `PENDING` + `nextRunAt`, 다 쓰면 `FAILED`.
  릴레이는 `status = PENDING and (next_run_at is null or next_run_at <= now)` 를 읽는다 (`isDue(now)`).
  **v0.0.5 에서 `next_run_at`, `last_error` 칸이 더해졌다** (Outbox 를 쓰는 서비스는 DDL 필요).
- 제네릭 타입 파라미터 이름은 그 타입을 쓰는 필드 이름이다 (`eventType` → `EVENT_TYPE`, `eventId` → `EVENT_ID`, `subject` → `SUBJECT_ID`).
  - 종류 필드(`*_TYPE`, `JOB_STATUS`, `REVOKE_REASON`)는 enum 이나 String 이며 문자열로 저장한다.
  - ID 필드는 서비스가 고른 타입의 컬럼이 된다 (Long → bigint, UUID → uuid / binary(16), String → varchar).
    폴리모픽 대상 ID(`targetId`, `aggregateId`)는 여러 테이블의 키를 담으므로 String 이고, 라이브러리가 형식을 정하는 ID(jti)는 UUID 다.
- refresh 토큰은 원문을 저장하지 않는다. 생성자가 원문을 받아 SHA-256 해시(`HashUtils`)만 저장하고, `matches(rawToken)` 로 확인한다.
  재사용이 탐지되면 같은 `familyId` 의 토큰을 모두 폐기하는 것은 서비스가 한다. `revoke()` 는 처음 폐기 기록을 유지한다.
- 시각은 서버 시간대와 무관하도록 `Instant`(UTC)로 저장한다.
- 생성자 / 수정자 / 삭제자는 `String` 이다. Spring Security 가 있으면 로그인 사용자의 `Authentication.getName()`
  (JWT 인증이면 `sub`)을 넣고, 로그인하지 않았거나 익명이면 null 이다. 다른 값을 넣으려면 `AuditorAware<String>` 빈을 등록한다.
- soft delete 는 `repository.delete()` 가 아니라 엔티티의 `delete()` 로 한다. `delete()` 는 삭제 시각만 기록하고,
  삭제자는 저장 직전에 리스너가 `AuditorAware` 로 채운다. 이미 삭제된 엔티티를 다시 삭제해도 처음 기록을 유지하며, `restore()` 로 되돌린다.
- 삭제된 행을 조회에서 빼는 것(`@SQLRestriction("deleted_at is null")`)은 서비스가 엔티티에 직접 붙인다.
  Hibernate 제약상 상위 클래스에 붙일 수 없고, 삭제된 데이터를 조회해야 하는 엔티티도 있기 때문이다.
- Auditing 은 자동 설정이 켠다. 서비스가 `@EnableJpaAuditing` 을 직접 선언해도 중복으로 켜지지 않는다.
  끄려면 `iturtle.jpa.auditing.enabled=false`.
- 통합 테스트는 테스트 전용(`testRuntimeOnly`) H2 로 한다. 배포물과 서비스에는 포함되지 않는다.

## 패키지 / 클래스

### `com.iturtle.jpa.entity`

| 클래스 | 책임 |
|---|---|
| `CreatedAtEntity` | `createdAt` 기록 |
| `TimeEntity` | + `updatedAt` |
| `AuditEntity` | + `createdBy`, `updatedBy` |
| `SoftDeleteTimeEntity` | `TimeEntity` + `deletedAt` (soft delete) |
| `SoftDeleteAuditEntity` | `AuditEntity` + `deletedAt`, `deletedBy` (soft delete) |
| `SoftDeletable` | soft delete 엔티티 공통 규약 (`delete()`, `restore()`, `isDeleted()`) |
| `SoftDeleteAuditingListener` | 삭제된 `SoftDeleteAuditEntity` 저장 직전에 `deletedBy` 를 채운다 |

### `com.iturtle.jpa.entity.storage`

| 클래스 | 책임 |
|---|---|
| `StorageEntity` | `CreatedAtEntity` + 오브젝트 스토리지 업로드 파일 정보(`storageKey`, `originalFilename`, `contentType`, `sizeBytes`), `createdBy` |
| `PolymorphicStorageEntity<TARGET_TYPE>` | `StorageEntity` + 대상 종류 / 식별자(`targetType`, `targetId`) |
| `StorageTimeEntity` | `TimeEntity` + 파일 정보만. 생성자 · 대상은 사용처가 감사자 타입과 함께 선언한다 — 대상을 나중에 붙이거나 감사자를 회원 PK(Long) 로 둘 때 |
| `SoftDeleteStorageEntity` | `SoftDeleteTimeEntity` + 파일 정보만(soft delete). 삭제자 · 대상은 사용처가 선언하고, 조회에서 빼려면 `@SQLRestriction("deleted_at is null")` 을 붙인다 |

### `com.iturtle.jpa.entity.messaging`

| 클래스 | 책임 |
|---|---|
| `OutboxEntity<EVENT_TYPE, EVENT_ID>` | `CreatedAtEntity` + 발행할 이벤트(`eventId: EVENT_ID`, `eventType: EVENT_TYPE`, `payload`)와 발행 진행 상황(`status`, `attempts`, `publishedAt`, `nextRunAt`, `lastError`). 재시도 `markFailed(error, BackoffPolicy)`, 발행할 차례 `isDue` |
| `PolymorphicOutboxEntity<EVENT_TYPE, AGGREGATE_TYPE, EVENT_ID>` | `OutboxEntity<EVENT_TYPE, EVENT_ID>` + 이벤트가 나온 aggregate 종류 / 식별자(`aggregateType: AGGREGATE_TYPE`, `aggregateId`) |
| `OutboxStatus` | `PENDING` → `PUBLISHED` / `FAILED` |
| `InboxEntity<EVENT_TYPE, MESSAGE_ID>` | `CreatedAtEntity` + 받은 메시지(`messageId: MESSAGE_ID` unique, `eventType: EVENT_TYPE`, `payload`)와 처리 진행 상황(`status`, `attempts`, `processedAt`) |
| `InboxStatus` | `RECEIVED` → `PROCESSED` / `FAILED` |

### `com.iturtle.jpa.entity.job`

| 클래스 | 책임 |
|---|---|
| `JobEntity<JOB_STATUS>` | `CreatedAtEntity` + 작업 진행 상황(`status: JOB_STATUS`)과 시작 / 종료 시각(`startedAt`, `finishedAt`). 자식이 상태 전이를 정할 때 `changeStatus` · `reopen` |
| `RetryableJobEntity` | `JobEntity<RetryableJobStatus>` + 시도 횟수(`attempts`), 다음 시도 시각(`nextRunAt`), 마지막 오류(`lastError`). `start` / `succeed` / `fail(error, BackoffPolicy)` / `retryNow` / `requeue` / `isDue` |
| `RetryableJobStatus` | `PENDING` → `RUNNING` → `SUCCEEDED`, 실패하면 `PENDING`(다음 시도) 또는 `FAILED`(다 씀) |

### `com.iturtle.jpa.entity.auth`

| 클래스 | 책임 |
|---|---|
| `JwtRefreshTokenEntity<SUBJECT_ID, REVOKE_REASON>` | `CreatedAtEntity` + 발급한 refresh 토큰(`subject: SUBJECT_ID`, `familyId` / `jti` / `previousJti`: UUID, `tokenHash`, `expiresAt`)과 폐기 기록(`revokedAt`, `revokedBy`, `revokedReason`) |

### `com.iturtle.jpa.auditing`

| 클래스 | 책임 |
|---|---|
| `SecurityAuditorAware` | 로그인 사용자 이름을 생성자 / 수정자 / 삭제자로 제공 (Spring Security 가 있을 때만 등록) |

### `com.iturtle.jpa.autoconfigure` (`common-jpa-starter` 에 있음)

| 클래스 | 책임 |
|---|---|
| `CommonJpaAutoConfiguration` | JPA Auditing 을 켜고, `AuditorAware` 빈이 없으면 `SecurityAuditorAware` 를 등록한다 |
