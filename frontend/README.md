# 빌려드립니다 프론트엔드

학생용 모바일 웹과 관리자용 데스크톱 웹을 React(JavaScript·JSX), Vite, React Router, Chart.js로 구현합니다.

## 1. 실행 환경

- Node.js 22.21.0 (`.nvmrc` 기준, `package.json` 허용 범위: 22.21.0 이상 23 미만)
- 실제 API 실행에 필요한 Spring Boot·MySQL 설정은 [루트 README](../README.md)의 설치 절차를 참고합니다.
- 테스트용 계정·데이터는 운영 계정·데이터와 분리합니다. 실제 비밀번호, API 키, 학생 개인정보를 저장소나 캡처에 포함하지 않습니다.

### 최신 코드 받기 (Windows PowerShell)

이미 복제한 저장소에서는 작업 중인 변경 사항을 먼저 확인하고, 통합 브랜치 `develop`을 받습니다.

```powershell
git status
git switch develop
git pull --ff-only origin develop
node -v
```

로컬 수정이나 분기된 커밋이 있으면 먼저 확인하고 정리합니다. 초기화 또는 강제 덮어쓰기는 하지 않습니다. 최초 복제 시에는 `git clone --branch develop https://github.com/dmu-loan/campus-loan.git`을 사용합니다.

### 실제 API 연결

Windows에서 처음 실행하는 경우 Docker Desktop, JDK 17, Node.js 22.21.0을 준비합니다. 저장소 루트에 `.env`가 없다면 `Copy-Item .env.example .env`로 생성한 후 DB 비밀번호와 최고 관리자 계정 비밀번호를 설정합니다. 기존 `.env`를 덮어쓰지 않습니다.

```powershell
docker compose up -d
docker compose ps
cd backend
.\gradlew.bat bootRun
```

MySQL이 healthy인 것을 확인하고 Spring을 실행합니다. 최고 관리자 계정은 `ADMIN_USERNAME`(기본 hanultari) 및 `ADMIN_PASSWORD`(8자 이상, UTF-8 72바이트 이하) 설정으로 자동 준비됩니다. 새 DB에는 초기 운영 정책만 들어가므로, 실제 신청·승인 검증 전에 테스트용 물품·고유번호·임원을 등록해야 합니다. 기본 운영 정책은 평일 09:00~17:00, 당일 반납 물품 신청 마감 16:30(서울 기준)입니다. 우산 등 다음 운영일 반납 물품은 운영 종료까지 신청할 수 있습니다. 테스트 DB에서만 운영 정책을 조정합니다. 실제 문자 발송을 방지하려면 테스트 환경의 `SOLAPI_API_KEY`, `SOLAPI_API_SECRET`, `SOLAPI_SENDER`를 모두 비워 둡니다. #47 병합 이후 Flyway V2는 문자 발송 상태 스키마를 갱신합니다. 발송 설정이 없으면 문자는 대기열에 남습니다. 같은 DB에 나중에 키를 설정하면 발송 조건을 충족하는 기존 대기 문자가 실제로 발송될 수 있으므로 실제 문자 테스트는 기존 DB와 분리된 새 테스트 DB와 동의한 본인 번호로만 진행합니다. `docker compose down -v`는 MySQL 볼륨의 모든 데이터를 삭제하므로 폐기 가능한 테스트 DB임을 확인한 경우에만 사용하며, 운영·공유 DB 및 보존할 데이터가 있는 DB에서는 실행하지 않습니다.

Spring 서버를 8080 포트에서 먼저 실행한 후, 별도 터미널에서 저장소 루트를 기준으로 실행합니다.

```sh
cd frontend
npm ci
npm run dev
```

Vite 기본 개발 주소는 `http://localhost:5173`입니다. `/api` 요청은 Spring(8080)으로 프록시됩니다. 실제 관리자 로그인에는 백엔드에서 발급한 테스트 계정을 사용합니다.

### 데모 및 빌드 미리보기

```sh
npm run dev -- --mode demo
# 또는
npm run build
npm run preview -- --mode demo
```

데모는 `demo / demo` 계정(ADMIN)과 일부 모의 API를 사용합니다. 실제 서버 연결·권한·외부 서비스 검증을 대체하지 않습니다. #96 병합으로 일반 개발·preview 모드에서는 모의 API를 제공하지 않으며, 기존 `/__mocks` 및 `/src/mocks` 경로 요청은 차단합니다. 데모 모드의 미지원 API는 501로 안내합니다. #98 병합으로 dev·preview 모두 데모 프록시를 비활성화하여 실제 서버로 전달하지 않으며, 일반 모드는 8080 프록시를 유지합니다. 실제 권한 및 데이터 변경 확인은 격리된 Spring 테스트 환경에서 수행합니다.

```sh
npm run preview
```

기본 preview는 빌드 산출물을 로컬에서 확인하는 용도입니다. 배포 환경에서는 화면 경로의 SPA fallback과 동일 출처의 `/api` 전달을 구성해야 합니다. 호스팅 및 CD 정책은 별도 결정 사항입니다.

## 2. 화면 경로

| 영역 | 경로 | 주요 기능 |
| --- | --- | --- |
| 학생 | `/`, `/apply` | 재고 확인·대여 신청 |
| 학생 | `/guide`, `/hours`, `/contact` | 이용 안내·운영시간·당직 연락 |
| 관리자 | `/admin/login`, `/admin` | 로그인·대시보드 |
| 관리자 | `/admin/requests`, `/admin/loans` | 신청 이력·승인·반납 |
| 관리자 | `/admin/stock`, `/admin/people` | 물품·학생·이용 제한 |
| 관리자 | `/admin/stats`, `/admin/audit` | 이용 통계·작업 이력 |
| 관리자 | `/admin/settings`, `/admin/staff` | 운영 정책·임원·계정 관리 |
| 관리자 | `/admin/duty` | 당직표 |

관리자 인증은 세션 쿠키와 CSRF 헤더를 사용합니다. 로그인·로그아웃·현재 계정 조회는 `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`입니다. MASTER 전용 동작은 화면과 서버에서 각각 권한을 확인하며, 최종 권한 판단은 서버가 담당합니다.

## 3. 파일 구성

```text
src/
├── main.jsx       React 앱 시작점
├── app/           라우팅
├── layouts/       학생·관리자 공통 레이아웃
├── components/    공통 UI
├── lib/           API 요청·세션·CSRF 처리
├── mocks/         모의 API·테스트 데이터
├── features/
│   ├── student/   물품·신청·안내
│   ├── admin/     대시보드·대여·재고·학생·통계·운영
│   └── auth/      관리자 인증
└── utils/         날짜·이미지 경로 등 공통 함수
tests/            Node 내장 테스트
```

## 4. 검사 및 시연

```sh
npm run lint
npm test
npm run build
```

GitHub Actions의 `frontend` 및 `ci-result`를 확인합니다. 단위 테스트·모의 fetch 성공과 실제 Spring·브라우저 검증 결과는 구분해 기록합니다.

최종 시연 동선 및 통합 QA 체크리스트는 [FE 최종 시연·검증](docs/qa-handover.md)를 참고합니다. 관리자 조회 실패·재조회 UI는 #89·#97에서 공통화했습니다. 실제 API·브라우저 검증 결과는 QA 체크리스트에 기록합니다.
