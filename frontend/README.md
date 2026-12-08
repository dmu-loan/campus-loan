# 빌려드립니다 프론트엔드

학생용 모바일 웹과 관리자용 데스크톱 웹을 React(JavaScript·JSX), Vite, React Router, Chart.js로 구현합니다.

## 1. 실행 환경

- Node.js 22.21.0 (`.nvmrc` 기준, `package.json` 허용 범위: 22.21.0 이상 23 미만)
- 실제 API 실행에 필요한 Spring Boot·MySQL 설정은 [루트 README](../README.md)의 설치 절차를 참고합니다.
- 테스트용 계정·데이터는 운영 계정·데이터와 분리합니다. 실제 비밀번호, API 키, 학생 개인정보를 저장소나 캡처에 포함하지 않습니다.

### 실제 API 연결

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

데모는 `demo / demo` 계정(ADMIN)과 일부 모의 API를 사용합니다. 실제 서버 연결·권한·외부 서비스 검증을 대체하지 않습니다. 구현되지 않은 데모 API는 실제 서버로 전달될 수 있으므로 운영 서버에 연결하지 않습니다. 기본 모드의 잔여 관리자 예시 데이터 경로 격리는 Issue #78에서 별도 마무리합니다.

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
| 관리자 | `/admin/duty` | 당직표 (PR #67 병합 후 사용) |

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

최종 시연 동선 및 통합 QA 체크리스트는 [FE 검증·인수인계](docs/qa-handover.md)를 참고합니다. 기능 PR이 모두 병합되면 잔여 경로와 데모 범위를 다시 확인합니다.
