# 🤝 협업 규칙

빌려드립니다 팀의 브랜치·커밋·PR·리뷰 규칙입니다. 프로젝트 소개와 실행 방법은 [README](README.md)를 참고하세요.

## 1. 브랜치 전략

```text
main (제출·발표용) ← develop (기본 브랜치, 통합) ← <type>/<영역>-<이슈번호>-<설명>
```

- `main`: 제출·발표용 안정 버전. `develop`에서 PR로만 병합하고 마일스톤마다 태그(`v0.1`, `v1.0`)를 붙입니다.
- `develop`: 개발 통합 브랜치이자 운영 배포 기준 브랜치. 직접 푸시는 막혀 있으며 작업 브랜치에서 PR로만 병합합니다.
- 작업 브랜치: 이슈 하나에 브랜치 하나. 최신 `develop`에서 분기하고 병합 후 삭제합니다.

**브랜치 이름: `타입/영역-이슈번호-설명`**

| 타입 | 설명 | 예시 |
| :--- | :--- | :--- |
| `feature` | 새로운 기능 추가 | `feature/be-12-items-api` |
| `fix` | 버그 수정 | `fix/be-20-umbrella-due` |
| `refactor` | 동작 변화 없는 구조 개선 | `refactor/fe-31-api-client` |
| `docs` | README 등 문서 수정 | `docs/common-5-readme` |
| `chore` | 빌드·설정·의존성·CI | `chore/common-2-ci` |

- 영역: `be`(백엔드), `fe`(프론트엔드), `common`(공통)
- 브랜치 이름에 `#`은 쓰지 않습니다. (셸에서 주석으로 처리될 수 있음)
- 브랜치는 **반나절~2일 안에 병합**할 수 있는 크기로 만듭니다.

### 이슈

- 작업 전 이슈를 먼저 만들고, 이슈 템플릿(기능·버그)에 맞춰 작성합니다.
- 이슈 페이지의 **Development → Create a branch**로 브랜치를 만들면 이슈와 자동으로 연결됩니다.
- 라벨: `BE`, `FE`, `feature`, `bug`, `api`, `db`, `docs`, `chore`

## 2. 커밋 메시지

```text
<type>(<scope>): <요약>
```

- type: `feat`, `fix`, `refactor`, `style`, `test`, `docs`, `chore`, `ci`
- scope: `be`, `fe`, `api`, `db`
- 요약은 한국어로, 마침표 없이 50자 이내
- 포맷만 바꾼 변경은 기능 변경과 섞지 않고 `style` 커밋으로 분리합니다.

```text
feat(be): 물품 목록 조회 API 구현
fix(be): 우산 반납 기한이 휴무일에 잡히는 문제 수정
style(fe): Prettier 적용
```

## 3. PR 전 확인

```bash
# 백엔드 (backend/)
./gradlew spotlessApply && ./gradlew check

# 프론트엔드 (frontend/)
npm run lint && npm run test && npm run build
```

PR과 `develop`·`main` 푸시 때 GitHub Actions가 바뀐 영역만 같은 검사를 실행합니다. 최종 결과 체크 `ci-result`가 통과해야 병합할 수 있습니다.

## 4. PR

- **제목:** `태그(영역): 작업 내용 요약 (#이슈번호)` — 예: `feat(be): 대여 신청 API 구현 (#12)`
- **본문:** `.github/pull_request_template.md`에 맞춰 작성합니다.
  1. 관련 이슈: `Closes #이슈번호`로 자동 연동
  2. 작업 내용: 핵심 변경 사항 요약
  3. 변경 영역: BE / FE / API 변경(노션 API 명세 수정) / DB 변경(마이그레이션 추가, 노션 ERD 수정)
  4. 확인 방법: 리뷰어가 따라 할 수 있는 확인 순서
  5. 스크린샷: 화면 변경 시 캡처 또는 GIF

## 5. 코드 리뷰

| 태그 | 의미 |
| :--- | :--- |
| `[P1] 필수` | 버그, 보안 문제, 규칙 위반 — 반드시 수정 후 병합 |
| `[P2] 권장` | 더 나은 구현 제안 — 합당한 이유가 있으면 유지 가능 |
| `[P3] 의견` | 가벼운 제안, 칭찬 |

- 리뷰 요청을 받으면 24시간 안에 응답합니다.
- 질문과 결정 사항은 PR·이슈 댓글로 남깁니다.

## 6. 병합 조건

- 상대방의 **Approve 1개 이상**과 **CI(`ci-result`) 통과**가 필요합니다. (GitHub Rulesets로 강제)
- 리뷰 댓글은 모두 해결(Resolve) 상태여야 합니다.
- 모든 피드백 반영 후 **PR을 올린 본인이 직접** 병합합니다.
  - 작업 브랜치 → `develop`: **Squash merge**
  - `develop` → `main`: **Merge commit** (Squash하면 두 브랜치 기록이 갈라져 다음 병합 때 충돌이 납니다)

## 7. 영역 규칙

- 각자 자기 영역(`backend/`, `frontend/`)만 수정합니다. 상대 영역을 고쳐야 하면 PR에서 상대방에게 리뷰를 요청합니다.
- 공용 파일(`.github/`, 루트 설정 파일, `docker-compose*.yml`)은 수정 전에 알립니다.
- 리뷰 담당자는 `CODEOWNERS`에 따라 자동 지정됩니다.

## 8. develop 동기화

- **새 작업 시작:** `git switch develop` → `git pull` → `git switch -c <브랜치명>`
- **PR에 충돌이 표시될 때:** 작업 브랜치에서 `git pull origin develop` → 충돌 해결 → 커밋 → 푸시
- 공유된(푸시된) 브랜치에서는 `push --force`를 사용하지 않습니다.
- 병합 후 로컬 정리: `git switch develop && git pull && git branch -d <브랜치명> && git fetch -p`
