<div align="center">

# 🎓 빌려드립니다

**빌리는 건 간편하게, 관리는 확실하게.**<br/>
동양미래대학교 한울타리 총학생회 물품 대여 관리 시스템

[![CI](https://github.com/dmu-loan/campus-loan/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/dmu-loan/campus-loan/actions/workflows/ci.yml)
[![Integration QA](https://github.com/dmu-loan/campus-loan/actions/workflows/integration-qa.yml/badge.svg?branch=develop)](https://github.com/dmu-loan/campus-loan/actions/workflows/integration-qa.yml)<br/>
![Java](https://img.shields.io/badge/Java-17-007396?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?style=flat-square&logo=react&logoColor=black)
![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=flat-square&logo=vite&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white)

| 🌐 서비스 | 🔐 관리자 | 🎬 시연 영상 | 📄 기획·설계 | 🗂️ ERD | 🎨 디자인 |
| :---: | :---: | :---: | :---: | :---: | :---: |
| [학생 화면](https://dmu-loan.duckdns.org) | [관리자 로그인](https://dmu-loan.duckdns.org/admin/login) | [YouTube](https://youtu.be/msQ9DK5V0uQ) | [Notion](https://app.notion.com/p/41c64f61b7398092851fefde2cb9892a) | [ERDCloud](https://www.erdcloud.com/d/9PnidSJwXh83WkF68DB) | [Figma](https://www.figma.com/design/U1mpPhUMA6jHK16Lz607kM/%EB%B9%8C%EB%A0%A4%EB%93%9C%EB%A6%BD%EB%8B%88%EB%8B%A4?node-id=0-1) |

</div>

---

## 👀 바로 확인하기

| 화면 | 확인 방법 |
| :--- | :--- |
| **학생 화면** | [서비스 주소](https://dmu-loan.duckdns.org)에 접속하면 로그인 없이 물품 현황·대여 신청·당직자 연결을 볼 수 있습니다. *(휴대폰 화면 기준)* |
| **관리자 화면 (데모)** | 운영 데이터 없이 둘러보려면 아래 [데모 모드](#1-데모-모드-백엔드db-없이-화면만-보기)로 실행한 뒤 `demo` / `demo`로 로그인합니다. 가짜 데이터만 쓰므로 운영 서버에 영향이 없습니다. |

> [!NOTE]
> 운영 시간(기본: 평일 09:00~17:00)이 아니면 학생 신청과 관리자 승인이 막힙니다. 화면에 "운영 시간이 아닙니다"가 보이면 정상입니다.

---

## 📢 프로젝트 소개

**빌려드립니다**는 총학생회가 운영하는 물품 대여 서비스를 하나의 웹사이트로 통합한 시스템입니다. 학생은 로그인 없이 대여 가능한 물품을 확인하고 신청하며, 총학생회 임원은 승인·고유번호 배정·반납·연체·재고·운영 일정·이용 통계를 한곳에서 관리합니다.

- **기획 배경:** 기존에는 Google Forms로 신청을 받고 스프레드시트에 대여·반납을 수기로 기록했습니다. 물품별 재고를 바로 확인하기 어렵고, 승인과 반납 이력이 여러 곳에 흩어져 담당자의 수작업에 의존했습니다.
- **사용자:**
  - **재학생:** 물품 조회, 대여 신청, 당직자 연락 *(로그인 없음)*
  - **총학생회 임원 (`ADMIN`):** 대여 승인, 반납 관리, 재고·운영·당직 설정, 통계 확인
  - **총학생회 회장단 (`MASTER`):** 임원 등록·관리자 계정 발급
- **핵심 가치:**
  - **실시간 재고와 자동 검사:** 운영시간·공휴일·시험기간·재고·이용 제한을 서버가 확인해 신청 가능 여부를 즉시 안내합니다.
  - **대여 이력의 일원화:** 신청부터 고유번호 배정, 보증금·학생증 수령, 반납, 연체 판정까지 하나의 흐름으로 기록합니다.
  - **임원 개인정보 보호:** 학생 화면에 임원의 이름·직급·전화번호를 표시하지 않고 당직자 전화 연결 버튼만 제공합니다.

### 👥 팀원

| 이름 | 역할 | 담당 영역 | GitHub |
| :---: | :---: | :--- | :---: |
| **이채린** | Backend · Infra | 레포 초기 설정, DB·API 설계, 대여·반납·운영 정책, 외부 API 연동, AWS 배포 | [@Chae102](https://github.com/Chae102) |
| **이효정** | Frontend | 학생용 모바일 UI, 관리자 데스크톱 UI, 데모 모드 | [@wendygirl1336](https://github.com/wendygirl1336) |

---

## 📱 주요 기능

| 대상 | 기능 | 설명 |
| :--- | :--- | :--- |
| **학생** | 물품 대여 현황 | 품목별 잔여 수량과 대여 가능 여부 확인 |
| | 대여 신청 | 유의사항 확인 → 학부·학과·학번·이름·연락처·물품 입력 → 반납 기한 확인 |
| | 당직자 전화 연결 | 임원 정보를 노출하지 않고 당직자 A/B 전화 연결 |
| | 이용 안내 | 보증금·학생증·반납 규정·운영시간·FAQ |
| **관리자** | 신청 승인 | 고유번호 선택, 담당 임원 지정, 보증금·학생증 수령 확인 |
| | 반납 처리 | 보증금·학생증 반환 확인, 재고 복구, 연체 판정·정정 |
| | 물품·재고 관리 | 품목·고유번호 등록, 사용 중지(`DISABLED`), 품목 사진 |
| | 운영·당직 관리 | 운영 요일·시간, 시험기간·임시 휴무, Google Sheets 당직표 연결 |
| | 연체·이용 제한 | 연체 3회 누적 시 자동 제한, 관리자 해제와 사유·이력 관리 |
| | 이용 통계 | 기간·품목·요일·시간대별 대여 현황 차트 |
| | 임원·계정 관리 | 임원 연락처·직급 관리, 관리자 계정 발급 (`MASTER`만) |
| **자동화** | 문자 알림 | SOLAPI로 승인·반납 안내·반납 완료·연체 문자 발송 |
| | 공휴일 휴무 | 공공데이터포털 특일 정보 API로 공휴일을 받아 자동 휴무 처리 |

### 📋 대여·반납 정책

| 구분 | 정책 |
| :--- | :--- |
| **보증금 / 신분 확인** | 현금 보증금 10,000원 이상과 학생증을 맡기고, 반납할 때 돌려받음 (못 받은 항목은 사유 기록) |
| **반납 기한** | 일반 물품은 대여 당일 운영 종료 시각, 우산은 다음 운영일 |
| **신청 마감** | 당일 반납 물품은 운영 종료 전 신청 마감 시각(기본 16:30)까지 |
| **휴무** | 운영시간 외, 시험기간, 공휴일, 관리자 지정 휴무일 |
| **이용 제한** | 연체 3회 누적 시 대여 자동 차단, 관리자가 사유를 남기고 해제 |

---

## 🏗️ 시스템 구성

```text
[학생 모바일 웹] ─┐                                  ┌─▶ [MySQL 8.4]
                 ├─▶ [Nginx + React SPA] ──REST──▶ [Spring Boot API] ─┼─▶ [SOLAPI 문자 발송]
[관리자 데스크톱] ─┘     HTTPS (Let's Encrypt)  세션+CSRF              ├─▶ [공공데이터포털 공휴일 API]
                                                                    └─▶ [Google Sheets 당직표 CSV]
```

- 학생과 관리자는 같은 웹사이트에 접속합니다. 학생 화면은 모바일 중심, 관리자 화면은 데스크톱 중심입니다.
- 운영 서버는 **AWS EC2 한 대**에 Docker Compose(`Nginx` · `Spring Boot` · `MySQL` · `Certbot`)로 배포했습니다.

### 🛠️ 기술 스택

| 분류 | 기술 |
| :--- | :--- |
| **Backend** | `Java 17` `Spring Boot 4.1` `Spring Security` `Spring Data JPA` `Flyway` |
| **Frontend** | `React 19` `React Router 7` `Vite 8` `Chart.js 4` |
| **Database** | `MySQL 8.4 (Docker)` |
| **External API** | `SOLAPI 문자` `공공데이터포털 특일 정보 API` `Google Sheets CSV` |
| **Test** | `JUnit 5` `Testcontainers (MySQL)` `Node test runner` |
| **Quality / CI** | `Spotless (google-java-format)` `ESLint` `GitHub Actions` |
| **Infra** | `AWS EC2` `Docker Compose` `Nginx` `Let's Encrypt` `DuckDNS` |
| **Collaboration** | `GitHub` `Notion` `Figma` |

---

## 🔍 구현하며 신경 쓴 점

| 주제 | 내용 |
| :--- | :--- |
| **동시 신청·승인** | 학번 → 신청 → 고유번호 순서로 행을 잠가(`PESSIMISTIC_WRITE`), 같은 학생이 여러 기기에서 동시에 신청하거나 두 관리자가 같은 고유번호를 동시에 배정해도 한 건만 처리됩니다. 반납·지각 정정도 학번을 먼저 잠가 교착을 막습니다. |
| **중복 접수 방지** | 신청서마다 토큰(`request_token`)을 붙여, 네트워크가 끊겨 같은 신청서를 다시 보내도 새로 접수하지 않고 처음 결과를 돌려줍니다. |
| **문자 발송** | 대여 트랜잭션 안에서 발송 대기(`PENDING`)로 저장한 뒤 별도 작업이 보냅니다. 대여가 취소되면 문자도 남지 않고, `(loan_id, type)` 유일 제약으로 같은 문자가 두 번 가지 않습니다. |
| **운영 일정 계산** | 운영 요일·시간, 공휴일, 시험기간, 임시 휴무를 한곳(`OperatingCalendar`)에서 계산해 신청 가능 여부와 반납 기한을 정합니다. |
| **관리자 보안** | BCrypt 비밀번호, 세션 + CSRF 토큰, `ADMIN`/`MASTER` 권한 구분. 비밀번호·권한이 바뀌면 `session_key`가 바뀌어 다른 기기의 로그인이 다음 요청부터 끊깁니다. |
| **로그인 시도 제한** | 같은 아이디로 15분 안에 10번 틀리면 15분 동안 로그인을 막고, Nginx가 IP마다 로그인 요청 횟수를 제한합니다. |
| **개인정보** | 학생 화면에 임원 정보를 노출하지 않습니다. 서버 접근 로그에는 검색어를 남기지 않고, 경로에 들어간 학번은 `***`로 가립니다. |

---

## 🚀 실행 방법

### 1. 데모 모드 (백엔드·DB 없이 화면만 보기)

Node.js `22.21` 이상(`frontend/.nvmrc`)만 있으면 됩니다. 모든 API를 가짜 데이터로 대신 응답합니다.

```bash
git clone https://github.com/dmu-loan/campus-loan.git
cd campus-loan/frontend
npm ci
npm run dev -- --mode demo
```

- **학생 화면:** http://localhost:5173
- **관리자 화면:** http://localhost:5173/admin/login *(아이디 `demo` / 비밀번호 `demo`)*

### 2. 전체 실행 (백엔드 + DB)

**준비물:** Docker Desktop, JDK 17(없으면 Gradle이 자동으로 내려받음), Node.js `22.21` 이상

```bash
# 1) 환경 변수: .env를 열어 비밀번호 값을 채웁니다 (.env는 커밋하지 않습니다)
cp .env.example .env

# 2) DB
docker compose up -d
docker compose ps            # campus-loan-mysql 이 healthy 인지 확인

# 3) 백엔드 (http://localhost:8080, 시작 시 Flyway가 테이블을 만듭니다)
cd backend
./gradlew bootRun

# 4) 프론트엔드 (새 터미널, http://localhost:5173, /api 요청은 8080으로 전달)
cd frontend
npm ci
npm run dev
```

> [!TIP]
> - 최고 관리자 계정은 서버가 시작될 때 `.env`의 `ADMIN_USERNAME`·`ADMIN_PASSWORD`로 자동으로 만들어집니다. 임원(`ADMIN`) 계정은 최고 관리자로 로그인한 뒤 **임원 관리**에서 발급합니다.
> - 운영 시간이 아니면 신청과 승인이 막힙니다. 로컬에서 언제든 테스트하려면 관리자 **운영 설정**에서 요일과 시간을 넓혀 주세요.

환경 변수 목록, 외부 API(공휴일·문자·당직표) 설정, 테스트 명령은 [backend/README.md](backend/README.md)에 있습니다.

---

## 📚 문서 안내

| 문서 | 내용 |
| :--- | :--- |
| [backend/README.md](backend/README.md) | 백엔드 실행·환경 변수·외부 API·패키지 구성·보안·테스트 |
| [frontend/README.md](frontend/README.md) | 프론트엔드 실행·데모 모드·화면 경로·파일 구성·검사 |
| [deploy/README.md](deploy/README.md) | AWS EC2 운영 배포·HTTPS·백업·재배포 절차 |
| [CONTRIBUTING.md](CONTRIBUTING.md) | 브랜치 전략·커밋 메시지·PR 리뷰·병합 규칙 |
| [Notion](https://app.notion.com/p/41c64f61b7398092851fefde2cb9892a) | 기획서·기능 명세·API 명세·회의록 |

---

## 📂 폴더 구조

```text
campus-loan/
├── backend/                  # Spring Boot API (담당: @Chae102)
├── frontend/                 # React SPA (담당: @wendygirl1336)
├── deploy/                   # 운영 배포 (Nginx 설정, 백업, 배포 절차)
├── qa/                       # 실제 Spring·MySQL 브라우저 통합 QA 스크립트
├── .github/                  # PR·이슈 템플릿, CODEOWNERS, CI
├── docker-compose.yml        # 로컬 MySQL
├── docker-compose.prod.yml   # 운영 배포
└── .env.example              # 환경 변수 목록
```

---

## 🤝 협업 규칙

브랜치 전략, 커밋 메시지, PR·코드 리뷰·병합 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 정리했습니다.

- **브랜치:** `main` ← `develop` ← 작업 브랜치(`타입/영역-이슈번호-설명`), 이슈 하나에 브랜치·PR 하나
- **커밋:** `<type>(<scope>): <요약>` *(예: `feat(be): 물품 목록 조회 API 구현`)*
- **병합:** 상대방 Approve 1개 이상 + CI(`ci-result`) 통과

---

## ⚠️ 문제 해결

<details>
<summary><b><code>docker compose up</code> 시 <code>Only one usage of each socket address</code> 오류가 나요.</b></summary>

PC에 설치된 MySQL이 3306 포트를 쓰고 있습니다. `.env`에서 `DB_PORT=3307`로 바꾼 뒤 다시 실행하세요.

</details>

<details>
<summary><b><code>docker</code> 명령을 찾을 수 없거나 <code>./gradlew test</code>가 Docker 오류로 실패해요.</b></summary>

Docker Desktop이 실행 중인지 확인하세요. 설치 직후라면 터미널을 새로 열어야 `docker` 명령이 인식됩니다.

</details>

<details>
<summary><b>CI에서 <code>spotlessJavaCheck</code>가 실패해요.</b></summary>

코드 포맷이 맞지 않아서입니다. JDK 17로 `./gradlew spotlessApply`를 실행한 뒤 다시 커밋하세요. (JDK 버전에 따라 줄바꿈 결과가 조금 다를 수 있습니다)

</details>

<details>
<summary><b>DB 비밀번호를 바꿨더니 백엔드가 DB에 접속하지 못해요.</b></summary>

MySQL 비밀번호는 컨테이너를 처음 만들 때만 적용됩니다. 지워도 되는 로컬 DB라면 `docker compose down -v` 후 `docker compose up -d` 하세요.

> ⚠️ `docker compose down -v`는 DB 데이터를 모두 지웁니다.

</details>

<details>
<summary><b><code>git commit</code> 때 <code>LF will be replaced by CRLF</code> 경고가 나와요.</b></summary>

Windows 줄바꿈 변환 안내입니다. 저장소는 `.gitattributes`로 LF를 사용하므로 무시해도 됩니다.

</details>
