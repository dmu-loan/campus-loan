# 🎓 빌려드립니다

> **빌리는 건 간편하게, 관리는 확실하게.** 동양미래대학교 한울타리 총학생회 물품 대여 관리 시스템

- **서비스 주소:** https://dmu-loan.duckdns.org
- **관리자 화면:** https://dmu-loan.duckdns.org/admin/login
- **시연 영상 (YouTube):** https://youtu.be/msQ9DK5V0uQ
- **기획·설계 문서 (Notion):** https://app.notion.com/p/41c64f61b7398092851fefde2cb9892a
- **화면 디자인 (Figma):** https://www.figma.com/design/U1mpPhUMA6jHK16Lz607kM/%EB%B9%8C%EB%A0%A4%EB%93%9C%EB%A6%BD%EB%8B%88%EB%8B%A4?node-id=0-1

<br/>

## 👀 바로 확인하기

| 화면 | 확인 방법 |
| :--- | :--- |
| **학생 화면** | 서비스 주소에 접속하면 로그인 없이 물품 현황·대여 신청·당직자 연결을 볼 수 있습니다. 휴대폰으로 보면 실제 사용 화면과 같습니다. |
| **관리자 화면 (데모)** | 운영 데이터 없이 둘러보려면 아래 [데모 모드](#1-데모-모드-백엔드db-없이-화면만-보기)로 실행한 뒤 `demo` / `demo`로 로그인합니다. 가짜 데이터만 쓰므로 무엇을 눌러도 운영 서버에 영향이 없습니다. |

> 운영 시간(기본: 평일 09:00~17:00)이 아니면 학생 신청과 관리자 승인이 막힙니다. 화면에 "운영 시간이 아닙니다"가 보이면 정상입니다.

<br/>

## 📢 프로젝트 소개

**빌려드립니다**는 총학생회가 운영하는 물품 대여 서비스를 하나의 웹사이트로 통합한 시스템입니다. 학생은 로그인 없이 대여 가능한 물품을 확인하고 신청하며, 총학생회 임원은 승인·고유번호 배정·반납·연체·재고·운영 일정·이용 통계를 한곳에서 관리합니다.

- **기획 배경:** 기존에는 Google Forms로 신청을 받고 스프레드시트에 대여·반납을 수기로 기록했습니다. 물품별 재고를 바로 확인하기 어렵고, 승인과 반납 이력이 여러 곳에 흩어져 담당자의 수작업에 의존했습니다.
- **사용자:**
  - **재학생:** 물품 조회, 대여 신청, 당직자 연락 (로그인 없음)
  - **총학생회 임원 (`ADMIN`):** 대여 승인, 반납 관리, 재고·운영·당직 설정, 통계 확인
  - **총학생회 회장단 (`MASTER`):** 임원 등록·관리자 계정 발급
- **핵심 가치:**
  - **실시간 재고와 자동 검사:** 운영시간·공휴일·시험기간·재고·이용 제한을 서버가 확인해 신청 가능 여부를 즉시 안내합니다.
  - **대여 이력의 일원화:** 신청부터 고유번호 배정, 보증금·학생증 수령, 반납, 연체 판정까지 하나의 흐름으로 기록합니다.
  - **임원 개인정보 보호:** 학생 화면에 임원의 이름·직급·전화번호를 표시하지 않고 당직자 전화 연결 버튼만 제공합니다.

### 팀원

| 이름 | 역할 | GitHub |
| :---: | :--- | :--- |
| **이채린** | 백엔드 · 레포 초기 설정, DB·API 설계, 대여·반납·운영 정책, 외부 API 연동, 배포 | [@Chae102](https://github.com/Chae102) |
| **이효정** | 프론트엔드 · 학생용 모바일 UI, 관리자 데스크톱 UI | [@wendygirl1336](https://github.com/wendygirl1336) |

<br/>

## 📱 주요 기능

| 대상 | 기능 | 설명 |
| :--- | :--- | :--- |
| **학생** | 물품 대여 현황 | 품목별 잔여 수량과 대여 가능 여부 확인 |
| | 대여 신청 | 유의사항 확인 → 학부·학과·학번·이름·연락처·물품 입력 → 반납 기한 확인 |
| | 당직자 전화 연결 | 임원 정보를 노출하지 않고 당직자 A/B 전화 연결 |
| | 이용 안내 | 보증금·학생증·반납 규정·운영시간·FAQ |
| **관리자** | 신청 승인 | 고유번호 선택, 담당 임원 지정, 보증금·학생증 수령 확인 |
| | 반납 처리 | 보증금·학생증 반환 확인, 재고 복구, 연체 판정·정정 |
| | 물품·재고 관리 | 품목·고유번호 등록, 사용 중지, 품목 사진 |
| | 운영·당직 관리 | 운영 요일·시간, 시험기간·임시 휴무, Google Sheets 당직표 연결 |
| | 연체·이용 제한 | 연체 3회 누적 시 자동 제한, 관리자 해제와 사유·이력 관리 |
| | 이용 통계 | 기간·품목·요일·시간대별 대여 현황 차트 |
| | 임원·계정 관리 | 임원 연락처·직급 관리, 관리자 계정 발급 (`MASTER`만) |
| **자동화** | 문자 알림 | SOLAPI로 승인·반납 안내·반납 완료·연체 문자 발송 |
| | 공휴일 휴무 | 공공데이터포털 특일 정보 API로 공휴일을 받아 자동 휴무 처리 |

### 대여·반납 정책

| 구분 | 정책 |
| :--- | :--- |
| 보증금 / 신분 확인 | 현금 10,000원 / 학생증 보관 |
| 반납 기한 | 일반 물품은 대여 당일 운영 종료 시각, 우산은 다음 운영일 |
| 신청 마감 | 당일 반납 물품은 운영 종료 전 신청 마감 시각(기본 16:30)까지 |
| 휴무 | 운영시간 외, 시험기간, 공휴일, 관리자 지정 휴무일 |
| 이용 제한 | 연체 3회 누적 시 대여 차단, 관리자가 사유를 남기고 해제 |

<br/>

## 🏗️ 시스템 구성

```text
[학생 모바일 웹] ─┐                                  ┌─▶ [MySQL 8.4]
                 ├─▶ [Nginx + React SPA] ──REST──▶ [Spring Boot API] ─┼─▶ [SOLAPI 문자 발송]
[관리자 데스크톱] ─┘     HTTPS (Let's Encrypt)  세션+CSRF              ├─▶ [공공데이터포털 공휴일 API]
                                                                    └─▶ [Google Sheets 당직표 CSV]
```

- 학생과 관리자는 같은 웹사이트에 접속합니다. 학생 화면은 모바일 중심, 관리자 화면은 데스크톱 중심입니다.
- 운영 서버는 AWS EC2 한 대에 Docker Compose(Nginx·Spring Boot·MySQL·Certbot)로 배포했습니다. 절차는 [deploy/README.md](deploy/README.md)에 있습니다.

### 기술 스택

| 분류 | 기술 |
| :--- | :--- |
| **Backend** | Java 17, Spring Boot 4.1, Spring Security, Spring Data JPA, Flyway |
| **Frontend** | React, React Router, Vite, Chart.js |
| **Database** | MySQL 8.4 (Docker) |
| **External** | SOLAPI 문자, 공공데이터포털 특일 정보 API, Google Sheets CSV |
| **Test** | JUnit 5, Testcontainers(실제 MySQL로 통합 테스트), Node test runner |
| **Quality / CI** | Spotless(google-java-format), ESLint, GitHub Actions |
| **Infra** | AWS EC2, Docker Compose, Nginx, Let's Encrypt, DuckDNS |
| **Collaboration** | GitHub, Notion, Figma |

<br/>

## 🔍 구현하며 신경 쓴 점

| 주제 | 내용 |
| :--- | :--- |
| **동시 신청·승인** | 학번·신청·고유번호 행을 정해진 순서로 잠가, 같은 학생이 여러 기기에서 동시에 신청하거나 두 관리자가 같은 고유번호를 동시에 배정해도 한 건만 처리됩니다. 동시 실행 테스트로 확인합니다. |
| **중복 접수 방지** | 신청서마다 토큰을 붙여, 네트워크가 끊겨 같은 신청서를 다시 보내도 새로 접수하지 않고 처음 결과를 돌려줍니다. |
| **문자 발송** | 문자를 바로 보내지 않고 대여 트랜잭션 안에서 발송 대기로 저장한 뒤 별도 작업이 보냅니다. 대여가 취소되면 문자도 남지 않고, 같은 문자가 두 번 가지 않습니다. |
| **운영 일정 계산** | 운영 요일·시간, 공휴일, 시험기간, 임시 휴무를 한곳(`OperatingCalendar`)에서 계산해 신청 가능 여부와 반납 기한을 정합니다. |
| **관리자 보안** | BCrypt 비밀번호, 세션 + CSRF 토큰, `ADMIN`/`MASTER` 권한 구분. 비밀번호·권한이 바뀌면 기존 로그인이 다음 요청부터 끊깁니다. 없는 아이디도 응답 시간을 같게 해 아이디 존재 여부를 알 수 없습니다. |
| **로그인 시도 제한** | 같은 아이디로 15분 안에 10번 틀리면 15분 동안 로그인을 막고, Nginx가 IP마다 로그인 요청 횟수를 제한해 비밀번호 대입을 막습니다. |
| **개인정보** | 학생 화면에 임원 정보를 노출하지 않고, 서버 접근 로그에서는 검색어와 경로의 학번을 가립니다. |

<br/>

## 🚀 실행 방법

### 1. 데모 모드 (백엔드·DB 없이 화면만 보기)

Node.js `22.21` 이상(`frontend/.nvmrc`)만 있으면 됩니다. 모든 API를 가짜 데이터로 대신 응답합니다.

```bash
git clone https://github.com/dmu-loan/campus-loan.git
cd campus-loan/frontend
npm ci
npm run dev -- --mode demo
```

- 학생 화면: http://localhost:5173
- 관리자 화면: http://localhost:5173/admin/login → 아이디 `demo`, 비밀번호 `demo`

### 2. 전체 실행 (백엔드 + DB)

**준비물:** Docker Desktop(MySQL·테스트용), JDK 17(없으면 Gradle이 자동으로 내려받음), Node.js 22.21 이상

```bash
# 1) 환경 변수: .env를 열어 비밀번호 값을 채웁니다. (.env는 커밋하지 않습니다)
cp .env.example .env

# 2) DB
docker compose up -d
docker compose ps            # campus-loan-mysql 이 healthy 인지 확인

# 3) 백엔드 (http://localhost:8080, 시작 시 Flyway가 테이블을 만듭니다)
cd backend
./gradlew bootRun

# 4) 프론트엔드 (http://localhost:5173, /api 요청은 8080으로 전달)
cd frontend
npm ci
npm run dev
```

최고 관리자 계정은 서버가 시작될 때 `.env`의 `ADMIN_USERNAME`·`ADMIN_PASSWORD`로 자동으로 만들어집니다. 임원(`ADMIN`) 계정은 최고 관리자로 로그인한 뒤 **임원 관리**에서 발급합니다.

- 새 DB에는 기본 운영 정책(평일 09:00~17:00, 당일 반납 신청 마감 16:30)과 공휴일 자동 휴무 설정만 들어 있습니다. 물품·고유번호·임원은 관리자 화면에서 등록합니다.
- 운영 시간이 아니면 신청과 승인이 막힙니다. 로컬에서 언제든 테스트하려면 **운영 설정**에서 요일과 시간을 넓혀 주세요.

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

> **기본값 있음** 변수는 줄을 지우면 기본값을 씁니다. `ADMIN_USERNAME=`처럼 **값만 비워 두면 빈 값**이 들어가 서버가 시작되지 않으니, 바꾸지 않을 때는 `.env.example`의 값을 그대로 두세요.

</details>

<details>
<summary><b>외부 API 설정 (선택)</b></summary>

외부 API 키가 없어도 서버는 정상으로 실행되고, 해당 기능만 동작하지 않습니다. API 키는 저장소나 채팅에 올리지 말고 각자 `.env`에만 넣습니다.

| 기능 | 준비 | 비워 두면 |
| :--- | :--- | :--- |
| 공휴일 | [공공데이터포털](https://www.data.go.kr) "특일 정보" 활용 신청 → 일반 인증키(Decoding)를 `HOLIDAY_API_KEY`에 입력. 서버 시작 시와 매일 04:00에 올해·내년 공휴일을 받아 오며, 로그에 `2026년 공휴일 N건을 갱신했습니다.`가 나오면 정상 | 새로 받아 오지 않음. DB에 이미 저장된 공휴일은 그대로 쓰임 (새 DB면 공휴일 없음) |
| 문자 | SOLAPI 가입 → 발신 번호 등록 → 잔액 충전 → API 키 발급(권한: 메시지 발송 > 문자, 허용 IP: 서버 고정 IP) | 문자를 보내지 않고 `sms_log`에 `PENDING`(발송 대기)으로 남겨 둠 |
| 당직표 | 시트를 "링크가 있는 모든 사용자 보기"로 공개 → 관리자 **당직표** 화면에서 주소 연결 (또는 `SHEETS_ID`) | 학생 화면의 오늘 당직자 연락처가 비어 있음 |

> ⚠️ **문자 테스트 주의:** 나중에 SOLAPI 키를 넣으면 발송 대기 중인 문자 가운데 조건을 충족하는 문자는 **실제로 발송될 수 있습니다.** (기록된 지 1시간이 지난 문자와 이미 반납된 대여의 안내 문자는 보내지 않고 `FAILED`로 정리) 실제 발송 테스트는 새로 만든 테스트 DB에서, 수신에 동의한 본인 번호로만 합니다.
>
> **당직표 형식:** 탭 이름은 `12월`처럼 "숫자+월", 탭 안에는 `2026년 12월` 같은 제목과 일~토 달력 칸에 날짜가 있어야 합니다.

</details>

### 3. 테스트와 자주 쓰는 명령

```bash
# DB (루트)
docker compose up -d         # MySQL 실행
docker compose down          # MySQL 중지 (데이터 유지)
docker compose down -v       # MySQL 초기화 (데이터 모두 삭제)

# 백엔드 (backend/)
./gradlew test               # 통합 테스트 (Docker 필요, Testcontainers가 MySQL을 띄움)
./gradlew spotlessApply      # 코드 포맷 자동 정리
./gradlew check              # 포맷 검사 + 테스트 (CI와 동일)

# 프론트엔드 (frontend/)
npm run lint                 # 린트 검사
npm run test                 # 테스트
npm run build                # 프로덕션 빌드
```

<br/>

## 📂 폴더 구조

```text
campus-loan/
├── backend/                          # Spring Boot (담당: @Chae102)
│   └── src/
│       ├── main/java/kr/ac/dongyang/loan/
│       │   ├── home/                 # 학생 홈 (운영 상태·물품 현황)
│       │   ├── item/                 # 품목·고유번호·사진
│       │   ├── rental/               # 대여 신청·승인·반납
│       │   ├── borrower/             # 학생·연체·이용 제한
│       │   ├── staff/                # 임원·관리자 계정
│       │   ├── auth/                 # 로그인
│       │   ├── policy/               # 운영시간·휴무·공휴일
│       │   ├── duty/                 # 당직표 연동
│       │   ├── notification/         # 문자 발송
│       │   ├── stats/                # 이용 통계
│       │   └── global/               # 보안, 예외 처리, 공통 설정
│       ├── main/resources/
│       │   ├── application*.yml      # 공통·로컬·운영 설정
│       │   └── db/migration/         # Flyway 마이그레이션
│       └── test/                     # Testcontainers 통합 테스트
├── frontend/                         # React (담당: @wendygirl1336)
│   └── src/
│       ├── features/student/         # 학생 화면 (모바일)
│       ├── features/admin/           # 관리자 화면 (데스크톱)
│       └── mocks/                    # 데모 모드용 가짜 API
├── deploy/                           # 운영 배포 (Nginx 설정, 백업, 배포 절차)
├── .github/                          # PR·이슈 템플릿, CODEOWNERS, CI
├── docker-compose.yml                # 로컬 MySQL
├── docker-compose.prod.yml           # 운영 배포
└── .env.example                      # 환경 변수 목록
```

### 백엔드 개발 원칙

1. **도메인 중심 패키지:** 기능별 패키지 안에 `Controller`, `Service`, `Repository`, `Entity`, `dto`를 함께 둡니다.
2. **계층 책임 분리:** Controller는 요청·응답만, Service는 비즈니스 로직만, Repository는 DB 접근만 담당합니다.
3. **Entity 비노출:** API 응답에는 Entity 대신 DTO를 사용합니다.
4. **스키마는 Flyway로만:** 테이블 변경은 새 마이그레이션 파일로 추가하고, 병합된 파일은 수정하지 않습니다.
5. **시간은 서울 기준:** 모든 업무 시각은 `Asia/Seoul` 기준으로 처리합니다.

<br/>

## 🤝 협업 규칙

브랜치 전략, 커밋 메시지, PR·코드 리뷰·병합 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 정리했습니다.

- `main` ← `develop` ← 작업 브랜치(`타입/영역-이슈번호-설명`), 이슈 하나에 브랜치·PR 하나
- 커밋: `feat(be): 물품 목록 조회 API 구현`처럼 `<type>(<scope>): <요약>`
- 병합: 상대방 Approve 1개 이상 + CI(`ci-result`) 통과

<br/>

## ⚠️ 문제 해결

**Q. `docker compose up` 시 `Only one usage of each socket address` 오류가 나요.**
> PC에 설치된 MySQL이 3306 포트를 쓰고 있습니다. `.env`에서 `DB_PORT=3307`로 바꾼 뒤 다시 실행하세요.

**Q. `docker` 명령을 찾을 수 없거나 `./gradlew test`가 Docker 오류로 실패해요.**
> Docker Desktop이 실행 중인지 확인하세요. 설치 직후라면 터미널을 새로 열어야 `docker` 명령이 인식됩니다.

**Q. CI에서 `spotlessJavaCheck`가 실패해요.**
> 코드 포맷이 맞지 않아서입니다. JDK 17로 `./gradlew spotlessApply`를 실행한 뒤 다시 커밋하세요. (JDK 버전에 따라 줄바꿈 결과가 조금 다를 수 있습니다)

**Q. DB 비밀번호를 바꿨더니 백엔드가 DB에 접속하지 못해요.**
> MySQL 비밀번호는 컨테이너를 처음 만들 때만 적용됩니다. 지워도 되는 로컬 DB라면 `docker compose down -v` 후 `docker compose up -d` 하세요. (데이터가 삭제됩니다)

**Q. `git commit` 때 `LF will be replaced by CRLF` 경고가 나와요.**
> Windows 줄바꿈 변환 안내입니다. 저장소는 `.gitattributes`로 LF를 사용하므로 무시해도 됩니다.
