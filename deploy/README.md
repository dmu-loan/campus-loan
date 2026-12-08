# 운영 배포

서버 한 대(Oracle Cloud 무료 VM)에 Docker Compose로 배포합니다.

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
| `deploy/nginx/default.conf.template` | HTTPS, `/api` 프록시, 화면 주소 새로고침 처리 |
| `deploy/backup.sh` | DB 백업 |

## 1. 서버 준비 (처음 한 번)

1. VM: Ubuntu 22.04 이상, **예약 공인 IP(고정 IP)** 할당
2. 포트 80, 443 열기: 클라우드 콘솔의 보안 목록과 서버 방화벽 **두 곳 모두**
   ```bash
   sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
   sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
   sudo netfilter-persistent save
   ```
3. 시간대와 Docker
   ```bash
   sudo timedatectl set-timezone Asia/Seoul
   curl -fsSL https://get.docker.com | sudo sh
   sudo usermod -aG docker $USER   # 다시 접속하면 sudo 없이 docker 사용
   ```
4. 도메인(DuckDNS 등)이 서버 고정 IP를 가리키는지 확인: `ping <도메인>`

## 2. 코드와 환경 변수

```bash
git clone https://github.com/dmu-loan/campus-loan.git
cd campus-loan
cp .env.example .env
nano .env
```

`.env`에서 운영 값을 채웁니다. 비밀번호는 새로 만든 강한 값을 쓰고, 이 파일은 서버에만 둡니다.

- 필수: `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `ADMIN_PASSWORD`, `DOMAIN`, `CERT_EMAIL`
- 선택: `HOLIDAY_API_KEY`, `SOLAPI_*`(서버 고정 IP로 발급한 운영 키), `SHEETS_ID`
- `DB_PORT`는 운영에서 쓰지 않습니다 (MySQL 포트를 열지 않음).

## 3. HTTPS 인증서 최초 발급 (처음 한 번)

Nginx는 인증서가 있어야 시작하므로, 먼저 certbot이 80번 포트로 직접 발급받습니다.

```bash
set -a; . ./.env; set +a
docker compose -f docker-compose.prod.yml run --rm -p 80:80 --entrypoint certbot certbot \
  certonly --standalone -d "$DOMAIN" -m "$CERT_EMAIL" --agree-tos --no-eff-email
```

이후 갱신은 certbot 서비스가 12시간마다 시도하고, Nginx는 6시간마다 새 인증서를 읽습니다.

## 4. 실행

```bash
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f backend   # "Started CampusLoanApplication" 확인
```

첫 실행 때 Flyway가 테이블을 만들고, `.env`의 `ADMIN_USERNAME`·`ADMIN_PASSWORD`로 최고 관리자 계정이 만들어집니다.

## 5. 첫 배포 점검

- [ ] `https://<도메인>` 접속, 자물쇠 표시, `http://`는 `https://`로 이동
- [ ] `/admin` 로그인·로그아웃, 새로고침 후 로그인 유지, 화면 주소에서 새로고침해도 화면 표시
- [ ] 운영 정책·물품·임원 등록 (새 DB는 운영 정책 기본값만 있음)
- [ ] 백엔드 로그에 `○○○○년 공휴일 N건을 갱신했습니다.` (공휴일 키를 넣은 경우)
- [ ] 당직표 시트 연결, 학생 홈 오늘 당직자 표시
- [ ] 본인 번호로 신청 → 승인 → 승인 문자 수신 (SOLAPI 키를 넣은 경우)
- [ ] 물품 사진 업로드·표시

## 6. 업데이트

```bash
git pull
docker compose -f docker-compose.prod.yml up -d --build
```

- 관리자 세션이 서버 메모리에 있어 **재배포하면 관리자는 다시 로그인**해야 합니다. 운영 시간 외에 배포하세요.
- DB 구조 변경은 Flyway 마이그레이션 파일(V3…)로 자동 적용됩니다. 배포 전에 백업하세요.

## 7. 백업과 복구

```bash
sh deploy/backup.sh                         # backups/에 압축 파일 생성 (14일 보관)
crontab -e                                  # 매일 자동 백업은 backup.sh 맨 위 예시 참고
```

복구 (기존 데이터를 덮어씀, 신중히):

```bash
gunzip -c backups/<파일>.sql.gz | docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"'
```

## 주의

- **backend는 한 개만 실행**합니다. 세션과 문자·공휴일 예약 작업이 서버 메모리에서 돌아가 여러 개면 문자가 중복 발송됩니다.
- 개발용 `docker-compose.yml`과는 프로젝트 이름(`campus-loan-prod`)과 볼륨이 분리되어 있습니다.
- `docker compose -f docker-compose.prod.yml down -v`는 **운영 DB와 인증서를 모두 지웁니다.** `-v` 없이 사용하세요.
