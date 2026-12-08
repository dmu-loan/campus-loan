# FE 최종 시연 · 통합 QA

관련 이슈: #81, #79, #77. 시연 준비 체크리스트 및 실행 증적입니다. 아래 미검증 표기는 최초 계획 당시 상태이며 최신 결과는 마지막 절을 기준으로 확인합니다.

## 시연 준비

- [x] 현재 develop cf3ca38 및 CI 48058095666 기록 (FE 73/73)
- [ ] 테스트 전용 DB, 가상 학생·물품·관리자 계정 준비 (새 DB는 운영 정책만 초기화; 물품·고유번호·임원 등록 필요)
- [ ] 외부 문자 발송 차단: `SOLAPI_API_KEY`, `SOLAPI_API_SECRET`, `SOLAPI_SENDER` 미설정 확인. 운영 키 및 실제 연락처 사용 금지.
- [ ] 실제 발송 테스트가 필요한 경우, 기존 대기 문자가 없는 새 격리 테스트 DB와 동의한 본인 번호만 사용. 기존 DB 초기화(`docker compose down -v`)는 데이터 전체 삭제이므로 폐기 가능한 로컬 테스트 DB임을 확인한 경우에만 허용하고 운영·공유 DB에서는 실행 금지.
- [ ] Flyway V2 적용 및 가짜 발송기 테스트 결과 확인. SENT는 SOLAPI 접수이지 단말 수신 확인이 아님.
- [ ] 서울 시간 기준 운영 가능 시간 및 휴무 조건 확인
- [ ] FE lint/test/build와 production preview 확인

## 시연 동선

| 순서 | 학생/관리자 | 확인할 동작 |
| --- | --- | --- |
| 1 | 학생 | 홈에서 잔여 수량·반납 기한·물품 상세 확인 |
| 2 | 학생 | 안내 → 신청 정보 입력 → 동의 → 접수 |
| 3 | 관리자 | 로그인 → 대기 신청 → 고유번호·담당 임원·보증금·신분 확인 → 승인 |
| 4 | 관리자 | 반납 처리 → 재고 복구 및 지각 판정 |
| 5 | 관리자 | 학생 이용 제한·해제 및 이력 조회 |
| 6 | 관리자 | 물품·사진·운영 정책·임원/당직 설정 확인 |
| 7 | 관리자 | 대시보드·통계·작업 이력 조회 |

## 검증 항목

| 영역 | 정상·예외 시나리오 | 관련 이슈 | 실제 통합 QA |
| --- | --- | --- | --- |
| 신청 | 운영 종료·재고 소진·물품 삭제·응답 유실·동일 토큰 재시도·중복 클릭 | #84 | 미검증 |
| 권한 | ADMIN/MASTER 메뉴 차이, 401/403/409, 비밀번호 변경 후 기존 세션 만료 | #37, #56 | 미검증 |
| 이미지 | 등록·교체 및 비정상 경로 차단 (사진만 삭제하는 API는 없음) | #53, #75 | 미검증 |
| 학생 검색 | 이름·학번 검색 후 주소 및 방문 기록 미노출, 상세 변경 후 재조회 | #54, #77 | 미검증 |
| 운영 정책 | 운영시간 변경, 휴무 등록·삭제, 공휴일 2000~2100 범위 | #55 | 미검증 |
| 당직표 | 시트 미연결·탭 없음·빈 탭·형식 오류 409 및 학생 연락 버튼 | #57 | 미검증 |
| 통계 | 동명 품목 ID 구분, 빈 구간 0건, 평균·비율 null | #59 | 미검증 |
| 관리자 오류 | 전체·일부 조회 실패, 버튼 중복 클릭 방지, 재조회 복구 | #85 | 미검증 |
| 접근성 | 320/390/402/768/1440px, Tab·Shift+Tab, 모달 Escape, 화면 읽기 및 포커스 | #79 | 미검증 |
| 보안 | 개인정보 저장·URL·콘솔·DOM·산출물·Mock 경로, CSRF 및 외부 URL | #71, #73, #77, #78 | 미검증 |

## 기존 자동화 증적 (2026-12-08)

| 기준 | 실행 | 결과 |
| --- | --- | --- |
| #92 병합 후 develop | [48018442134](https://github.com/dmu-loan/campus-loan/actions/runs/48018442134) | 52/52, lint·build 성공 |
| #93 최신 head 검증 | [48018713872](https://github.com/dmu-loan/campus-loan/actions/runs/48018713872) | 57/57, lint·build 성공 |
| #89 최신 head 검증 | [48018860809](https://github.com/dmu-loan/campus-loan/actions/runs/48018860809) | 56/56, lint·build 성공 |
| #62 병합 후 develop | [48019384485](https://github.com/dmu-loan/campus-loan/actions/runs/48019384485) | CI 성공 |
| #93 병합 후 develop | [48019528593](https://github.com/dmu-loan/campus-loan/actions/runs/48019528593) | CI 성공 |
| #46 병합 후 develop (BE) | [48020967449](https://github.com/dmu-loan/campus-loan/actions/runs/48020967449) | backend check 성공 |
| #67·#89 병합 후 develop (FE) | [48025593536](https://github.com/dmu-loan/campus-loan/actions/runs/48025593536) | 65/65, lint·build 성공 |
| #96 개별 PR | [48025734911](https://github.com/dmu-loan/campus-loan/actions/runs/48025734911) | 67/67, lint·build 성공 (이후 병합) |
| #97 개별 PR | [48025992401](https://github.com/dmu-loan/campus-loan/actions/runs/48025992401) | 65/65, lint·build 성공 (이후 병합) |

#47 병합 후 [BE CI 48032586923](https://github.com/dmu-loan/campus-loan/actions/runs/48032586923) 성공, #96 병합 후 [FE CI 48033140295](https://github.com/dmu-loan/campus-loan/actions/runs/48033140295) 성공. #97 병합 커밋 `fba0757`의 [FE CI 48033265413](https://github.com/dmu-loan/campus-loan/actions/runs/48033265413) 67/67 성공. #98 데모 프록시 완전 분리 [CI 48035803671](https://github.com/dmu-loan/campus-loan/actions/runs/48035803671) 70/70 성공 후 병합; 가상 HTTP 서버로 Vite dev/preview 일반·데모 4개 조합을 검증했습니다. #98 병합 후 [CI 48043887103](https://github.com/dmu-loan/campus-loan/actions/runs/48043887103) 및 #95 병합 후 [CI 48044011300](https://github.com/dmu-loan/campus-loan/actions/runs/48044011300) 모두 70/70 성공. #100 루트 README도 병합되었습니다. BE #47 이후 운영 소스는 유지되었고 #103 동시 승인 테스트가 추가되었습니다. [#103 병합 후 Gradle check 성공](https://github.com/dmu-loan/campus-loan/actions/runs/48057466783). #105 입력 오류 안내 한국어화 병합 및 [FE CI 73/73](https://github.com/dmu-loan/campus-loan/actions/runs/48058095666) 성공. 전체 검사 결과는 별도 확인합니다.

최신 FE develop 및 BE 검증은 변경 영역별 실행입니다. 최종 develop의 FE·BE 동시 검사와 실제 브라우저 QA는 별도 실행합니다. 실제 브라우저·Spring 통합 결과를 자동화 증적으로 대체하지 않습니다.

## 완료 전 확인

- [x] #67·#89 및 BE #41~46 병합 확인
- [x] BE #47 최종 병합 확인 (`fbf0ca7`)
- [x] #47 병합 후 [develop BE CI 성공](https://github.com/dmu-loan/campus-loan/actions/runs/48032586923)
- [x] 실제 통합 검증 (#101 검증 기준 커밋; 최종 develop 회귀는 별도)
- [x] #96 Mock 격리와 #97 오류 UI 확대 리뷰·병합 확인
- [x] #98 실제 Vite dev/preview 일반·데모 4조합 HTTP 검증 및 병합
- [x] 브라우저 주입 503 후 실제 Spring 정상 응답 복구 확인 (서버 장애 자체는 미재현)
- [x] README 경로·실행·데모 범위 및 당일 반납 물품 신청 마감 기준 갱신
- [ ] 실제 QA 결과, 문제 재현 조건, 캡처(개인정보 제거) 및 GitHub Issue 기록
- [ ] FE Notion 작업 보드·최종 시연·검증 문서의 병합 후 상태 최종 갱신

### BE 담당 통합 검증 공유 (2026-12-08)

BE 담당이 develop `68a1389`에서 격리 MySQL DB 및 문자 키 미설정으로 실제 API 69개 항목 정상 확인을 공유했습니다. 인증·세션·물품·신청 토큰·승인·반납·학생 제한·운영 설정·당직·통계·이력 및 문자 PENDING 기록을 포함합니다. 이는 BE 담당의 실행 보고이며 본 FE 브라우저 테스트에서 실제 Spring을 실행한 결과는 아닙니다. 최신 FE·BE 연결 화면 E2E, 운영시간 현장 확인, 실제 문자 수신 및 모바일 실기기는 별도 확인합니다.

## 실제 통합 QA 실행 증적 (2026-12-09)

- develop `cf3ca38`, #101 head `0163877`, CI 병합 커밋 `c888158`: [일반 CI](https://github.com/dmu-loan/campus-loan/actions/runs/48097011789), [Integration QA](https://github.com/dmu-loan/campus-loan/actions/runs/48097011799). FE lint/test 75/75 (실패·skip 0)/build, BE Gradle check/bootJar 및 Chromium·Spring·MySQL 8.4 통합 23개 그룹 통과. 격리 DB, 문자 SENT 0.
- 실제 비로그인 학생 신청, 로그인/CSRF, 승인·반납·재고 복구, 사진 형식/5MB 초과 거절, 물품 숨김 409, 지각 횟수 정정·제한 필터·해제 시 횟수 보존, 휴무 날짜 검사·등록·삭제를 확인. 관리자 11개 조회 유형의 503은 브라우저에 주입하고 재조회는 실제 Spring으로 전달하여 정상 복구를 확인(서버 자체 장애는 미재현).
- #107 head `98893f4` [CI 74/74](https://github.com/dmu-loan/campus-loan/actions/runs/48096795888): 실제 production 빌드 + demo preview Chromium 390px 학생 홈 및 연락 화면의 정상 미등록 상태 확인. #101과 별도 PR 실행 결과.
- #54·#55·#85 완료 조건 확인 및 종료. #53·#56·#57·#78·#79·#81은 각 잔여 조건 및 리뷰/병합을 관리한다.
- 최종 FE PR 병합 이후 develop 전체 회귀, 자동 연체 누적·시간 경계, 실기기 Safari/Chrome·스크린리더, 외부 서비스 연동은 별도 확인. 배포 및 운영 검증은 BE/배포 담당 범위이며 이 문서에서 완료 처리하지 않는다.

### 후속 검증 기록 (2026-12-09)

- #101 head `4c44766`, CI 병합 커밋 `16ca795`: [일반 CI](https://github.com/dmu-loan/campus-loan/actions/runs/48098429150), [Integration QA 25/25](https://github.com/dmu-loan/campus-loan/actions/runs/48098429156) 성공. FE 75/75·lint/build, BE check/bootJar, SENT 0. 오래된 재고 응답 상태에서 실제 409·UI 재조회, ADMIN 조회 전용·403, 계정 발급·비밀번호 변경에 따른 기존 세션 만료·비활성화 추가 확인. #53 완료 종료.
- #107 head `7c2f9a8` [CI 74/74](https://github.com/dmu-loan/campus-loan/actions/runs/48098820742): 실제 demo preview 두 화면 및 가상 응답 당직 전화 링크/개인정보 비노출·조회 오류 복구·관리자 시트 저장/재조회·월 선택 확인. 실제 Sheets 및 전화 앱 연동과 구분.
- BE Gradle check에는 AdminStaffApiTests의 마지막 MASTER 권한 강등 방지·본인 비활성화 409, AdminLoanApiTests의 연체 3회 자동 제한, OperatingCalendarTests의 마감 정각·다음 운영일(주말/공휴일/중단) 및 StudentApiTests의 당일 품목 마감 구분이 포함된다. 이는 BE 테스트 결과이며 브라우저 종단 간 실행 결과와 구분한다. FE item-availability.test.js에도 서버 시각 마감 경계 검증이 포함된다.
- 모바일 실기기/Safari/스크린리더, 실제 외부 연동과 #101·#107 병합 후 develop 회귀는 남아 있다. 배포 관련 #108/#109는 이채린 담당이며 FE 작업 대상에서 제외한다.

### 최종 리뷰 기준 증적 (2026-12-09 01:05 KST)

- #101 head `46140d1`, CI 병합 커밋 `cc89a16`: [일반 CI](https://github.com/dmu-loan/campus-loan/actions/runs/48100782639), [Integration QA 26그룹](https://github.com/dmu-loan/campus-loan/actions/runs/48100782666) 성공. FE75/75·실패/skip 0·lint/build, BE check/bootJar, 격리 DB SENT 0. 이전 25그룹에 MASTER 본인 비활성화 409·활성 상태 유지 검증 추가. 마지막 MASTER 강등 보호는 BE AdminStaffApiTests에서 확인. #56 종료.
- 현재 종료: #53·#54·#55·#56·#85. #57·#78·#79·#81은 각각 실제 외부 연동/관련 PR 병합, 접근성 실기기, 최종 문서 및 develop 회귀 조건에 따라 관리한다.
- 다음 순서: #101·#107 동료 승인 및 순차 병합 → develop Actions의 일반 CI와 Integration QA 성공 및 FE 테스트 수 확인 → 해당 SHA/실행 URL을 PR·Issue·Notion에 기록 → #78/#81 완료 조건 재판정. #108/#109 배포 작업은 이채린 담당.

### 실기기 확인용 체크리스트 (#79, #57)

아래 항목은 아직 실행하지 않은 수동 검증이다. 개인정보 없는 데모 또는 발송 차단된 격리 환경을 사용한다. 시연용 실제 서비스/공유 DB에는 시험 신청·권한 변경을 임의로 수행하지 않는다.

| 대상 | 확인 방법 | 기대 결과 |
| --- | --- | --- |
| 모바일 Safari/Chrome | 학생 홈→상세→안내→신청→동의 화면, 세로/가로 및 키보드 열린 상태 | 가로 넘침·버튼 가림 없음, 입력값 유지 |
| VoiceOver/TalkBack | 제목·버튼·선택 상태·필수 입력·오류 문구 읽기, 모달 열기/닫기 | 읽기 순서·레이블 일치, 포커스 복귀 |
| 관리자 Chrome/Edge | Tab/Shift+Tab, 차트 수치 보기, 긴 제목, 오류 재조회 | 포커스 표시·표/차트 가독성·버튼 중복 클릭 방지 |
| 실제 당직 (#57) | 동의한 테스트 연락처/시트로 월 변경·연결 후 재조회, 학생 전화 링크 | 해당 월 데이터/오류/빈 상태 구분, 실명·직급·번호 텍스트 비노출, 전화 앱 진입(실제 통화 불필요) |

기록: 기기/OS/브라우저 버전 · 검증 SHA · 수행 일시 · 화면/동작 · PASS/FAIL/미검증 · 재현 절차 및 개인정보 제거 캡처.
