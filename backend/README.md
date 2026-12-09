<div align="center">

# ⚙️ 빌려드립니다 백엔드

학생 신청부터 승인·반납·연체·운영 일정까지 업무 규칙을 처리하는 REST API 서버

![Java](https://img.shields.io/badge/Java-17-007396?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-CC0200?style=flat-square&logo=flyway&logoColor=white)
![Testcontainers](https://img.shields.io/badge/Testcontainers-291A3F?style=flat-square&logo=testcontainers&logoColor=white)

[← 전체 README](../README.md) · [API 명세·기획 (Notion)](https://app.notion.com/p/41c64f61b7398092851fefde2cb9892a) · [ERD (ERDCloud)](https://www.erdcloud.com/d/9PnidSJwXh83WkF68DB) · [배포 절차](../deploy/README.md)

</div>

---

## 🚀 실행

**준비물:** Docker Desktop, JDK 17 (없으면 Gradle 툴체인이 자동으로 내려받음)

```bash
# 저장소 루트에서
cp .env.example .env          # 비밀번호 값 채우기 (.env는 커밋하지 않음)
docker compose up -d          # MySQL 8.4
docker compose ps             # campus-loan-mysql 이 healthy 인지 확인

# backend/ 에서 (Windows는 .\gradlew.bat)
./gradlew bootRun             # http://localhost:8080
```

- 기본 프로필은 `local`이고, 루트의 `.env`를 자동으로 읽습니다. 운영 서버는 `prod` 프로필로 실행됩니다.
- 시작할 때 Flyway가 `db/migration`의 스키마를 적용하고, `.env`의 `ADMIN_USERNAME`·`ADMIN_PASSWORD`로 최고 관리자(`MASTER`) 계정을 만들거나 비밀번호를 맞춥니다.
- 새 DB에는 기본 운영 정책(평일 09:00~17:00, 당일 반납 신청 마감 16:30)과 공휴일 자동 휴무 설정만 들어 있습니다. 물품·고유번호·임원은 관리자 화면에서 등록합니다.

<details>
<summary><b>환경 변수 목록</b></summary>

| 변수 | 구분 | 설명 |
| :--- | :--- | :--- |
| `DB_PASSWORD` | 필수 | 앱이 사용할 MySQL 계정 비밀번호 |
| `MYSQL_ROOT_PASSWORD` | 필수 | MySQL root 비밀번호 |
| `ADMIN_PASSWORD` | 필수 | 최고 관리자 비밀번호. 8자 이상, UTF-8 72바이트 이하 |
| `DB_NAME`, `DB_USERNAME` | 기본값 있음 | 앱이 사용할 MySQL DB·계정 (기본 `campus_loan`, `campus`) |
| `DB_PORT` | 기본값 있음 | MySQL 포트 (기본 3306, PC에 MySQL이 있으면 3307) |
| `ADMIN_USERNAME` | 기본값 있음 | 최고 관리자 아이디. 영문 소문자·숫자 4~20자 |
| `HOLIDAY_API_KEY` | 선택 | 공공데이터포털 특일 정보 API 키 |
| `SOLAPI_API_KEY`, `SOLAPI_API_SECRET`, `SOLAPI_SENDER` | 선택 | 문자 발송 (SOLAPI). 하나라도 없으면 문자를 보내지 않음 |
| `SHEETS_ID` | 선택 | 당직표 Google Sheets 문서 ID. 관리자 화면에서 연결해도 됨 |

> ⚠️ **기본값 있음** 변수는 줄을 지우면 기본값을 씁니다. `ADMIN_USERNAME=`처럼 **값만 비워 두면 빈 값**이 들어가 서버가 시작되지 않으니, 바꾸지 않을 때는 `.env.example`의 값을 그대로 두세요.

</details>

<details>
<summary><b>외부 API 설정 (선택)</b></summary>

외부 API 키가 없어도 서버는 정상으로 실행되고, 해당 기능만 동작하지 않습니다. API 키는 저장소나 채팅에 올리지 말고 각자 `.env`에만 넣습니다.

| 기능 | 준비 | 비워 두면 |
| :--- | :--- | :--- |
| **공휴일** | [공공데이터포털](https://www.data.go.kr) "특일 정보" 활용 신청 → 일반 인증키(Decoding)를 `HOLIDAY_API_KEY`에 입력. 로그에 `2026년 공휴일 N건을 갱신했습니다.`가 나오면 정상 | 새로 받아 오지 않음. DB에 이미 저장된 공휴일은 그대로 쓰임 |
| **문자** | SOLAPI 가입 → 발신 번호 등록 → 잔액 충전 → API 키 발급(권한: 메시지 발송 > 문자, 허용 IP: 서버 고정 IP) | 보내지 않고 `sms_log`에 `PENDING`(발송 대기)으로 남겨 둠 |
| **당직표** | 시트를 "링크가 있는 모든 사용자 보기"로 공개 → 관리자 **당직표** 화면에서 주소 연결 (또는 `SHEETS_ID`) | 학생 화면의 오늘 당직자 연락처가 비어 있음 |

> ⚠️ **문자 테스트 주의:** 나중에 SOLAPI 키를 넣으면 발송 대기 중인 문자 가운데 조건을 충족하는 문자는 **실제로 발송될 수 있습니다.** (기록된 지 1시간이 지난 문자와 이미 반납된 대여의 안내 문자는 보내지 않고 `FAILED`로 정리) 실제 발송 테스트는 새로 만든 테스트 DB에서, 수신에 동의한 본인 번호로만 합니다.

> 📌 **당직표 형식:** 탭 이름은 `12월`처럼 "숫자+월", 탭 안에는 `2026년 12월` 같은 제목과 일~토 달력 칸에 날짜가 있어야 합니다.

</details>

---

## 🧪 테스트

```bash
./gradlew test               # 통합 테스트 (Docker 필요, Testcontainers가 MySQL 8.4를 띄움)
./gradlew spotlessApply      # 코드 포맷 자동 정리 (google-java-format)
./gradlew check              # 포맷 검사 + 테스트 (CI와 동일)
```

H2 같은 대체 DB 대신 **운영과 같은 MySQL 8.4**로 테스트해, 잠금·유일 제약·CHECK 제약까지 실제와 같게 확인합니다. 외부 서비스는 가짜 응답과 가짜 발송기로 대신해 비용과 실제 발송 없이 검사합니다. 테스트 126개 전체 통과.

| 테스트 | 확인 범위 |
| :--- | :--- |
| `StudentApiTests` · `OperatingCalendarTests` | 학생 조회·신청, 운영일·신청 마감·반납 기한 |
| `ApplicationConcurrencyTests` | 같은 학번의 동시 신청과 중복 처리 |
| `ApprovalConcurrencyTests` | 같은 신청·같은 고유번호 동시 승인 시 한 건만 성공, 학생 재신청과 승인이 겹쳐도 교착 없음 |
| `AuthApiTests` | 로그인·세션·권한·CSRF |
| `AdminLoanApiTests` | 승인, 고유번호 배정, 반납, 정산, 지각 정정 |
| `AdminItemApiTests` · `ItemConcurrencyTests` | 재고·사진·고유번호, 숨김과 신청의 동시 처리 |
| `AdminBorrowerApiTests` | 학생 이력, 이용 제한, 연체 횟수 변경 |
| `AdminPolicyApiTests` · `HolidaySyncTests` | 운영 설정, 공휴일 조회와 실패 시 기존 데이터 보존 |
| `AdminStaffApiTests` · `StaffConcurrencyTests` | 임원·계정 변경, 마지막 `MASTER` 보호 |
| `DutySheetParserTests` · `DutyApiTests` | 당직표 형식, 시트 연결과 조회 응답 |
| `AdminStatsApiTests` | 기간·품목별 통계, 대시보드, 작업 이력 |
| `SmsJobTests` · `SolapiResponseTests` | 문자 예약·발송 상태, 업체 응답, 중복 방지 |

> [!TIP]
> 백엔드 테스트와 별도로, GitHub Actions의 **Integration QA**가 실제 Spring·MySQL에 브라우저를 붙여 학생·관리자 화면 흐름 26개 항목을 검사합니다 (`qa/integration.mjs`).

---

## 📦 패키지 구성

기능(도메인)별 패키지 안에 `Controller` · `Service` · `Repository` · `Entity` · `dto`를 함께 둡니다.

```text
src/main/java/kr/ac/dongyang/loan/
├── auth/           # 로그인·로그아웃·세션 조회, 로그인 시도 제한, 최초 MASTER 계정 생성
├── home/           # 학생 홈 (운영 상태·품목·재고·반납 기한)
├── rental/         # 대여 신청, 승인·취소, 반납·정산, 지각 정정
├── item/           # 품목, 고유번호, 품목 사진
├── borrower/       # 학생 이력, 이용 제한, 연체 누적
├── policy/         # 운영 정책, 휴무, 공휴일, 운영 달력 계산
├── staff/          # 임원과 관리자 계정
├── duty/           # Google Sheets 당직표
├── notification/   # 문자 대기열·발송·예약
├── stats/          # 대시보드 지표, 이용 통계
└── global/         # security(보안), error(예외), audit(작업 이력), setting, time
src/main/resources/
├── application.yml            # 공통 설정 (기본 프로필 local)
├── application-local.yml      # 로컬 MySQL 접속
├── application-prod.yml       # 운영 (보안 쿠키, 프록시 헤더)
└── db/migration/              # V1__init.sql (16개 테이블), V2__sms_log_sending_status.sql
```

### 개발 원칙

1. **도메인 중심 패키지:** 한 기능을 고칠 때 관련 코드를 한 패키지 안에서 찾을 수 있게 합니다.
2. **계층 책임 분리:** Controller는 요청 검증·응답만, Service는 업무 규칙과 트랜잭션만, Repository는 DB 접근만 담당합니다.
3. **Entity 비노출:** API 요청·응답에는 Entity 대신 DTO(`record`)를 사용합니다.
4. **스키마는 Flyway로만:** 테이블 변경은 새 마이그레이션 파일(`V3__...`)로 추가하고, 병합된 파일은 수정하지 않습니다. JPA는 `ddl-auto: validate`로 검사만 합니다.
5. **시간은 서울 기준:** 업무 시각은 `Asia/Seoul` 기준이며, 현재 시각은 `Clock` 빈으로 주입받아 테스트에서 시간을 고정합니다.
6. **생성자 주입:** 모든 의존성은 생성자로 받고 `final` 필드로 둡니다.

---

## 🔌 API 개요

요청·응답은 JSON, 필드 이름은 camelCase입니다. 요청·응답 필드와 오류 조건 전체는 [Notion API 명세](https://app.notion.com/p/41c64f61b7398092851fefde2cb9892a)에 있습니다.

| 구분 | 주소 | 권한 |
| :--- | :--- | :---: |
| 학생 | `GET /api/home` · `POST /api/applications` · `GET /api/duty/today` · `GET /api/items/{id}/image` | 없음 |
| 인증 | `POST /api/auth/login` · `POST /api/auth/logout` · `GET /api/auth/me` | 로그인만 없음 |
| 신청·대여 | `/api/admin/applications/**` (목록·상세·승인·취소) · `/api/admin/loans/**` (목록·반납·정산·지각 정정) | `ADMIN` |
| 물품 | `/api/admin/items/**` (품목·사진·고유번호 추가) · `/api/admin/units/{id}` | `ADMIN` |
| 학생 관리 | `/api/admin/borrowers/**` (이력·이용 제한·연체 횟수) | `ADMIN` |
| 운영 | `/api/admin/policy` · `/api/admin/closures/**` · `/api/admin/holidays` · `/api/admin/duty/**` | `ADMIN` |
| 통계·이력 | `GET /api/admin/dashboard` · `GET /api/admin/stats` · `GET /api/admin/audit` | `ADMIN` |
| 임원·계정 | `GET /api/admin/staff` | `ADMIN` |
| | `POST`·`PATCH`·`DELETE`·`PUT` `/api/admin/staff/**` | `MASTER` |

### 오류 응답

```json
{ "message": "화면에 그대로 보여 줄 안내 문구", "code": "CONCURRENT_REQUEST" }
```

| 상태 | 의미 |
| :---: | :--- |
| `400` | 입력 형식 오류 (필수값, 길이, 형식, 사진 5MB 초과) |
| `401` / `403` | 로그인 필요·아이디 또는 비밀번호 불일치 / 권한 부족·CSRF 토큰 없음 |
| `404` | 대상 없음 |
| `409` | 업무 상태 때문에 처리 불가 (운영 시간 아님, 재고 없음, 이미 처리됨 등). `code: CONCURRENT_REQUEST`면 동시 요청과 겹친 것이므로 다시 보내도 됨 |
| `429` | 로그인 시도 초과 |

---

## 🔐 보안·동시성·스케줄

<details>
<summary><b>관리자 인증과 권한</b></summary>

| 항목 | 적용 방식 |
| :--- | :--- |
| 인증 | Spring Security 세션(`JSESSIONID`, SameSite=Lax, 45분). SPA라 formLogin·HTTP Basic은 쓰지 않고 JSON 로그인 |
| CSRF | `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 헤더로 보냄. GET이 아닌 모든 요청에 적용 (학생 신청 포함) |
| 비밀번호 | `DelegatingPasswordEncoder` 기반 BCrypt |
| 로그인 실패 | 아이디가 없어도 더미 해시와 비교해 응답 시간을 같게 함. 아이디별 15분에 10회 실패하면 15분 잠금 (429) |
| 세션 고정 방지 | 로그인할 때 세션 ID와 CSRF 토큰을 새로 발급 |
| 권한 | `ADMIN` / `MASTER`, `RoleHierarchy`로 MASTER가 ADMIN 권한 포함 |
| 계정 변경 반영 | `AdminSessionFilter`가 요청마다 `session_key`를 확인해, 비밀번호 변경·계정 회수 시 즉시 로그아웃, 권한 변경 시 세션 갱신 |

</details>

<details>
<summary><b>동시 요청 처리</b></summary>

- **같은 신청서 재전송:** 신청 토큰(`request_token`, UNIQUE)을 먼저 조회해, 응답이 끊겨 다시 보내도 새로 만들지 않고 처음 결과를 돌려줍니다.
- **행 잠금 순서:** 학번 → 신청 → 고유번호 순서로 `PESSIMISTIC_WRITE` 잠금을 걸어, 신청·승인·반납이 동시에 들어와도 교착 없이 한 줄로 처리합니다.
- **제약 위반·교착:** `DataIntegrityViolationException`·`ConcurrencyFailureException`은 409 + `CONCURRENT_REQUEST`로 바꿔 다시 시도하도록 안내합니다. 처음 신청하는 학번이 동시에 들어오면 컨트롤러가 최대 두 번 재시도합니다.
- **마지막 MASTER 보호:** 활동 중인 MASTER 행을 잠가, 동시에 강등·비활성화해도 최고 관리자가 최소 한 명 남습니다.

</details>

<details>
<summary><b>예약 작업</b></summary>

| 작업 | 주기 | 내용 |
| :--- | :--- | :--- |
| 문자 발송 | 10초마다 | `PENDING` 문자를 `SENDING`으로 커밋한 뒤 SOLAPI로 보내고 `SENT`/`FAILED` 기록. 서버가 도중에 꺼져 `SENDING`으로 남은 문자는 다시 보내지 않고 `FAILED`로 정리 |
| 문자 예약 | 1분마다 | 반납 안내(당일 반납은 기한 1시간 전, 다음 운영일 반납은 그날 운영 시작), 연체 안내(기한 직후) 등록 |
| 공휴일 갱신 | 서버 시작 시, 매일 04:00 | 올해·내년 공휴일을 받아 교체. 실패·빈 응답이면 기존 데이터 유지 |
| 당직표 캐시 | 요청 시 | 같은 시트·같은 달은 1분, 조회 실패는 30초 동안 결과를 재사용 |

</details>
