# 운영 배포

AWS EC2 서버 한 대에 Docker Compose로 배포합니다. AWS 무료 플랜 계정은 리전이 하나로 정해지므로(이 프로젝트는 시드니 ap-southeast-2) 그 리전에서 만듭니다. 리전과 관계없이 서버 시간대는 아래에서 `Asia/Seoul`로 맞추고, 컨테이너도 `TZ=Asia/Seoul`로 실행되어 대여·문자 시각은 한국 시간 기준입니다. 다른 클라우드의 Ubuntu VM에서도 절차는 같고, 방화벽(포트 열기) 방법만 다릅니다.

```text
사용자 ─HTTPS─▶ web(Nginx) ─┬─ /       → React 빌드 파일
                            └─ /api/*  → backend(Spring Boot) ─▶ mysql (외부 비공개)
                 certbot: Let's Encrypt 인증서 발급·갱신
```

| 파일 | 역할 |
| :--- | :--- |
| `docker-compose.prod.yml` | 운영 서비스 4개 (web, backend, mysql, certbot) |
| `backend/Dockerfile`, `frontend/Dockerfile` | 이미지 빌드 |
| `backend/src/main/resources/application-prod.yml` | 운영 DB 접속, HTTPS 인식, 보안 쿠키 |
| `deploy/nginx/default.conf.template` | HTTPS, `/api` 프록시, 화면 주소 새로고침 처리, 개인정보 없는 접근 로그 |
| `deploy/backup.sh` | DB 백업 (실패 감지, 권한 제한) |

## 1. 서버 준비 (처음 한 번)

1. EC2 인스턴스: Ubuntu 22.04 이상(예: t3.small 이상, 디스크 20GB 이상), **탄력적 IP(고정 IP)** 연결
2. 보안 그룹 인바운드 규칙
   - 80, 443(TCP): `0.0.0.0/0`
   - 22(SSH): **내 IP만**
   - MySQL 포트(3306)는 열지 않습니다.
3. 시간대와 Docker
   ```bash
   sudo timedatectl set-timezone Asia/Seoul
   curl -fsSL https://get.docker.com | sudo sh
   sudo usermod -aG docker $USER   # 다시 접속하면 sudo 없이 docker 사용
   ```
4. 도메인(DuckDNS 등)이 서버 고정 IP를 가리키는지 확인: `ping <도메인>`

## 2. 코드와 환경 변수

배포 기준은 **`develop` 브랜치**입니다. develop에는 PR과 CI(`ci-result`) 통과를 거친 코드만 들어옵니다.
받기 전에 GitHub에서 develop 최신 커밋의 CI가 통과했는지 확인하고, 시연 직전에는 develop 병합을 멈춰 배포 커밋을 고정합니다.

```bash
git clone -b develop https://github.com/dmu-loan/campus-loan.git
cd campus-loan
git log --oneline -1          # 배포하는 커밋을 기록해 두세요
```

`.env`는 **처음 한 번만** 만듭니다. 이미 있으면 덮어쓰지 마세요(DB 비밀번호가 바뀌면 기존 DB에 접속하지 못합니다).

```bash
[ -e .env ] || cp .env.example .env
chmod 600 .env
nano .env
```

- 필수: `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `ADMIN_PASSWORD`, `DOMAIN`
- `CERT_EMAIL`은 선택입니다(비우면 이메일 없이 인증서를 등록).
- 비밀번호는 새로 만든 강한 값을 씁니다. `.env.example`의 `change-me` 값을 그대로 쓰면 안 됩니다.
  ```bash
  grep -n 'change-me' .env && echo "기본 비밀번호를 바꾸세요" || echo OK
  ```
- 선택: `HOLIDAY_API_KEY`, `SOLAPI_*`(서버 고정 IP로 발급한 운영 키), `SHEETS_ID`
- `DB_PORT`는 운영에서 쓰지 않습니다 (MySQL 포트를 열지 않음).
- `.env`는 서버에만 두고 커밋하거나 메신저로 보내지 않습니다. 이미지 빌드에도 들어가지 않습니다(`.dockerignore`).

## 3. HTTPS 인증서 최초 발급 (처음 한 번)

Nginx는 인증서가 있어야 시작하므로, 먼저 certbot이 80번 포트로 직접 발급받습니다.

```bash
set -a; . ./.env; set +a
docker compose -f docker-compose.prod.yml run --rm -p 80:80 --entrypoint certbot certbot \
  certonly --standalone -d "$DOMAIN" --agree-tos --non-interactive \n  $([ -n "$CERT_EMAIL" ] && echo "-m $CERT_EMAIL --no-eff-email" || echo --register-unsafely-without-email)
```

이후 갱신은 certbot 서비스가 12시간마다 시도하고, Nginx는 6시간마다 새 인증서를 읽습니다.

## 4. 실행

```bash
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f backend   # "Started CampusLoanApplication" 확인
curl -fsS https://<도메인>/api/home > /dev/null && echo OK
```

첫 실행 때 Flyway가 테이블을 만들고, `.env`의 `ADMIN_USERNAME`·`ADMIN_PASSWORD`로 최고 관리자 계정이 만들어집니다.

## 5. 첫 배포 점검

- [ ] `https://<도메인>` 접속, 자물쇠 표시, `http://`는 `https://`로 이동
- [ ] `/admin` 로그인·로그아웃, 새로고침 후 로그인 유지, 화면 주소에서 새로고침해도 화면 표시
- [ ] 운영 정책·물품·임원 등록 (새 DB는 운영 정책 기본값만 있음)
- [ ] 백엔드 로그에 `○○○○년 공휴일 N건을 갱신했습니다.` (공휴일 키를 넣은 경우)
- [ ] 당직표 시트 연결, 학생 홈 오늘 당직자 표시
- [ ] 물품 사진 업로드·표시
- [ ] 접근 로그에 개인정보가 없는지: 가상 학번(예: `20990001`)·가상 이름으로 이용자 검색·상세 조회 후
  ```bash
  docker compose -f docker-compose.prod.yml logs web | grep -E '20990001|q=' || echo "개인정보 없음"
  ```
- [ ] 실제 문자 확인(SOLAPI 키를 넣은 경우): **본인이나 동의한 팀원 번호로만** 신청 → 승인 → 승인 문자 수신. 다른 사람 번호로 시험하지 않습니다.

## 6. 업데이트

```bash
bash deploy/backup.sh                       # 배포 전 백업
git fetch origin
git switch develop && git pull --ff-only   # develop 최신 CI 통과 확인 후
git log --oneline -1                        # 배포하는 커밋 기록
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps
curl -fsS https://<도메인>/api/home > /dev/null && echo OK
```

- Nginx는 Docker 내부 DNS로 backend 주소를 10초마다 다시 찾으므로, backend만 새로 만들어져도 web을 재시작할 필요가 없습니다. 위 `curl`이 실패하면 `docker compose -f docker-compose.prod.yml restart web` 후 다시 확인하세요.
- **Nginx 설정(`deploy/nginx/default.conf.template`)이 바뀐 배포**는 `docker compose -f docker-compose.prod.yml restart web`을 꼭 실행합니다. 설정 파일은 이미지가 아니라 서버 파일을 연결해 쓰므로 `--build`만으로는 web이 새 설정을 읽지 않을 수 있습니다. (변경 여부: `git diff <이전 커밋> --stat -- deploy/nginx`)
- 관리자 세션이 서버 메모리에 있어 **재배포하면 관리자는 다시 로그인**해야 합니다. 운영 시간 외에 배포하세요.
- DB 구조 변경은 Flyway 마이그레이션 파일(V3…)로 자동 적용됩니다.

## 7. 백업과 복구

### 백업

```bash
bash deploy/backup.sh       # backups/에 압축 파일 생성 (14일 보관)
```

- 덤프나 압축이 실패하면 오류로 끝나고, 미완성 파일과 기존 백업은 그대로 둡니다(오래된 백업은 성공했을 때만 정리).
- 백업 폴더는 소유자만 읽을 수 있습니다(`700`, 파일 `600`). 백업에는 학번·이름·연락처가 들어 있으니 서버 밖으로 옮길 때도 공유 폴더에 두지 마세요.

매일 새벽 3시 자동 백업:

```bash
mkdir -p ~/campus-loan/backups && chmod 700 ~/campus-loan/backups
crontab -e
# 아래 줄 추가 (경로는 실제 저장소 위치로)
0 3 * * * cd /home/ubuntu/campus-loan && bash deploy/backup.sh >> backups/backup.log 2>&1
```

다음 날 `tail backups/backup.log`에 `백업 완료`가 있는지 확인합니다.

### 복구 전 확인 (격리 DB)

운영 DB를 덮어쓰기 전에, 백업 파일이 제대로 들어가는지 임시 DB에서 먼저 확인합니다.

```bash
f=backups/<파일>.sql.gz
docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "CREATE DATABASE restore_check"'
gunzip -c "$f" | docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" restore_check'
docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "SELECT COUNT(*) FROM restore_check.item; SELECT COUNT(*) FROM restore_check.loan"'
docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "DROP DATABASE restore_check"'
```

### 운영 DB 복구 (기존 데이터를 덮어씀, 신중히)

복구 중에 예약 작업(문자 발송 등)이 돌지 않도록 **backend를 먼저 멈춥니다.**

```bash
bash deploy/backup.sh                                   # 현재 상태도 백업
docker compose -f docker-compose.prod.yml stop backend
gunzip -c backups/<파일>.sql.gz | docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"'
docker compose -f docker-compose.prod.yml start backend
curl -fsS https://<도메인>/api/home > /dev/null && echo OK
```

## 주의

- **backend는 한 개만 실행**합니다. 세션과 문자·공휴일 예약 작업이 서버 메모리에서 돌아가 여러 개면 문자가 중복 발송됩니다.
- 개발용 `docker-compose.yml`과는 프로젝트 이름(`campus-loan-prod`)과 볼륨이 분리되어 있습니다.
- `docker compose -f docker-compose.prod.yml down -v`는 **운영 DB와 인증서를 모두 지웁니다.** `-v` 없이 사용하세요.
- Nginx 접근 로그는 쿼리 문자열을 남기지 않고, 이용자 API 경로의 학번을 `***`로 가립니다.
