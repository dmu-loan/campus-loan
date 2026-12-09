<div align="center">

# 🖥️ 빌려드립니다 프론트엔드

학생용 모바일 웹과 관리자용 데스크톱 웹을 하나의 React SPA로 구현합니다.

![React](https://img.shields.io/badge/React-19-61DAFB?style=flat-square&logo=react&logoColor=black)
![React Router](https://img.shields.io/badge/React%20Router-7-CA4245?style=flat-square&logo=reactrouter&logoColor=white)
![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=flat-square&logo=vite&logoColor=white)
![Chart.js](https://img.shields.io/badge/Chart.js-4-FF6384?style=flat-square&logo=chartdotjs&logoColor=white)
![Node.js](https://img.shields.io/badge/Node.js-22.21-5FA04E?style=flat-square&logo=nodedotjs&logoColor=white)

[← 전체 README](../README.md) · [백엔드 README](../backend/README.md) · [Figma 시안](https://www.figma.com/design/U1mpPhUMA6jHK16Lz607kM/%EB%B9%8C%EB%A0%A4%EB%93%9C%EB%A6%BD%EB%8B%88%EB%8B%A4?node-id=0-1) · [최종 시연·검증](docs/qa-handover.md)

</div>

---

## 🚀 실행

**준비물:** Node.js `22.21.0` (`.nvmrc` 기준, `package.json` 허용 범위: 22.21.0 이상 23 미만)

### 1. 데모 모드 (백엔드 없이)

```bash
cd frontend
npm ci
npm run dev -- --mode demo
```

- **학생 화면:** http://localhost:5173
- **관리자 화면:** http://localhost:5173/admin/login *(아이디 `demo` / 비밀번호 `demo`, 권한 `ADMIN`)*

> [!NOTE]
> 데모는 모의 API와 가짜 데이터만 사용하며, 실제 서버로 요청을 보내지 않습니다(#98). 데모에서 지원하지 않는 API는 501로 안내합니다. 일반 개발·preview 모드에서는 모의 API를 제공하지 않고 `/__mocks`, `/src/mocks` 요청을 차단합니다(#96). 데모는 실제 서버 연결·권한·외부 서비스 검증을 대신하지 않습니다.

### 2. 실제 API 연결

Spring 서버(8080)를 먼저 실행합니다. DB·환경 변수·관리자 계정 준비는 [백엔드 README](../backend/README.md#-실행)를 따릅니다.

```bash
cd frontend
npm ci
npm run dev                  # http://localhost:5173, /api 요청은 Spring(8080)으로 전달
```

- 실제 관리자 로그인에는 백엔드에서 발급한 테스트 계정을 사용합니다.
- 새 DB에는 운영 정책만 들어 있으므로, 신청·승인을 확인하기 전에 관리자 화면에서 테스트용 물품·고유번호·임원을 등록합니다.

> [!WARNING]
> 실제 문자 발송을 막으려면 테스트 환경의 `SOLAPI_API_KEY`, `SOLAPI_API_SECRET`, `SOLAPI_SENDER`를 모두 비워 둡니다. `docker compose down -v`는 MySQL 데이터를 모두 지우므로, 폐기해도 되는 테스트 DB에서만 사용합니다.

<details>
<summary><b>최신 코드 받기 (Windows PowerShell)</b></summary>

이미 복제한 저장소에서는 작업 중인 변경 사항을 먼저 확인하고, 통합 브랜치 `develop`을 받습니다.

```powershell
git status
git switch develop
git pull --ff-only origin develop
node -v
```

로컬 수정이나 분기된 커밋이 있으면 먼저 확인하고 정리합니다. 초기화나 강제 덮어쓰기는 하지 않습니다. 처음 복제할 때는 `git clone --branch develop https://github.com/dmu-loan/campus-loan.git`을 사용합니다.

</details>

<details>
<summary><b>빌드 미리보기</b></summary>

```bash
npm run build
npm run preview                    # 빌드 결과 확인 (/api는 8080으로 전달)
npm run preview -- --mode demo     # 빌드 결과를 데모 데이터로 확인
```

preview는 빌드 결과를 로컬에서 확인하는 용도입니다. 운영 환경에서는 Nginx가 화면 경로의 SPA fallback과 같은 출처의 `/api` 전달을 맡습니다([배포 절차](../deploy/README.md)).

</details>

---

## 🗺️ 화면 경로

| 영역 | 경로 | 주요 기능 |
| :--- | :--- | :--- |
| 학생 | `/`, `/apply` | 재고 확인·대여 신청 |
| 학생 | `/guide`, `/hours`, `/contact` | 이용 안내·운영시간·당직 연락 |
| 관리자 | `/admin/login`, `/admin` | 로그인·대시보드 |
| 관리자 | `/admin/requests`, `/admin/loans` | 신청 이력·승인·반납 |
| 관리자 | `/admin/stock`, `/admin/people` | 물품·학생·이용 제한 |
| 관리자 | `/admin/stats`, `/admin/audit` | 이용 통계·작업 이력 |
| 관리자 | `/admin/settings`, `/admin/staff` | 운영 정책·임원·계정 관리 |
| 관리자 | `/admin/duty` | 당직표 |

관리자 인증은 세션 쿠키와 CSRF 헤더를 사용합니다(`POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`). `MASTER` 전용 동작은 화면과 서버에서 각각 권한을 확인하며, 최종 판단은 서버가 합니다.

---

## 🔍 구현하며 신경 쓴 점

| 주제 | 내용 |
| :--- | :--- |
| **공통 API 클라이언트** | `lib/apiClient.js`가 같은 출처 요청만 허용하고(`mode: same-origin`, `redirect: error`), 변경 요청에 CSRF 토큰을 붙이며, 서버의 `message`를 화면에 전달합니다. |
| **신청 재시도** | 응답이 끊기면 같은 토큰과 입력으로 다시 보내, 중복 접수 없이 처음 결과(승인·취소 포함)를 받아 옵니다. |
| **조회 오류 복구** | 관리자 10개 화면에 공통 오류 패널을 적용해, 조회 실패 시 검색 조건을 유지하고 다시 불러오기를 제공합니다(#89·#97). |
| **개인정보** | 브라우저에는 학부·학과만 저장하고, 학번·이름·연락처가 주소나 저장소에 남지 않게 했습니다. |
| **접근성** | 대화상자 이름과 닫은 뒤 포커스 복귀, 안내 메뉴 선택 상태, 글자 대비, 신청 단계 포커스 이동을 적용했습니다. |
| **성능** | 신청·안내·로그인 화면을 나눠 필요할 때 불러와 학생 첫 화면 JavaScript를 약 4.9% 줄였습니다(#88). |

---

## 📂 파일 구성

```text
src/
├── main.jsx       # React 앱 시작점
├── app/           # 라우팅
├── layouts/       # 학생·관리자 공통 레이아웃
├── components/    # 공통 UI
├── lib/           # API 요청·세션·CSRF 처리
├── mocks/         # 데모 모드 모의 API·테스트 데이터
├── features/
│   ├── student/   # 물품·신청·안내
│   ├── admin/     # 대시보드·대여·재고·학생·통계·운영
│   └── auth/      # 관리자 인증
└── utils/         # 날짜·이미지 경로 등 공통 함수
tests/             # Node 내장 테스트
docs/              # 최종 시연·통합 QA 문서
```

---

## 🧪 검사

```bash
npm run lint                 # ESLint
npm test                     # Node 내장 테스트 (77개)
npm run build                # 프로덕션 빌드
```

GitHub Actions의 `frontend`와 `ci-result` 결과를 확인합니다. 실제 Spring·MySQL에 브라우저를 붙인 통합 QA는 **Integration QA** 워크플로가 실행합니다. 단위 테스트·모의 fetch 결과와 실제 서버·브라우저 검증 결과는 구분해 기록하며, 최종 시연 동선과 체크리스트는 [최종 시연·검증](docs/qa-handover.md)에 있습니다.
