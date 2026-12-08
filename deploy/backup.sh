#!/usr/bin/env bash
# 운영 DB 백업 (물품 사진도 DB에 있으므로 이 파일 하나로 전체 데이터가 백업됩니다)
# 사용: 저장소 루트에서 bash deploy/backup.sh  → backups/campus_loan-YYYYMMDD-HHMM.sql.gz
# 매일 자동 실행(cron)과 복구 방법은 deploy/README.md의 "백업과 복구"를 참고하세요.
set -euo pipefail
umask 077

cd "$(dirname "$0")/.."
mkdir -p backups
chmod 700 backups

name="campus_loan-$(date +%Y%m%d-%H%M).sql.gz"
tmp="backups/.${name}.tmp"
trap 'rm -f "$tmp"' EXIT

# pipefail이 있어 mysqldump가 실패하면 gzip이 성공해도 여기서 멈춥니다.
docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysqldump --single-transaction --routines -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' \
  | gzip > "$tmp"

# 압축이 온전한지, 덤프가 끝까지 기록됐는지(마지막 줄의 완료 표시) 확인합니다.
if ! gzip -t "$tmp" || ! gzip -dc "$tmp" | tail -n 1 | grep -q '^-- Dump completed'; then
  echo "백업 실패: 덤프가 완전하지 않습니다. 기존 백업은 지우지 않았습니다." >&2
  exit 1
fi

# 확인을 마친 파일만 최종 이름으로 바꿉니다(같은 폴더 안 이동이라 중간 상태가 남지 않음).
mv "$tmp" "backups/$name"
trap - EXIT

# 이번 백업이 성공했을 때만 14일이 지난 백업을 지웁니다.
# 중요한 백업은 서버 밖(내 PC, 클라우드 저장소)에도 복사해 두세요.
find backups -name 'campus_loan-*.sql.gz' -mtime +14 -delete
echo "백업 완료: backups/$name"
