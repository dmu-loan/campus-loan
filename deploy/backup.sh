#!/bin/sh
# 운영 DB 백업 (물품 사진도 DB에 있으므로 이 파일 하나로 전체 데이터가 백업됩니다)
# 사용: 저장소 루트에서 sh deploy/backup.sh  → backups/campus_loan-YYYYMMDD-HHMM.sql.gz
# 매일 새벽 3시 자동 실행 예: crontab -e 에
#   0 3 * * * cd /home/ubuntu/campus-loan && sh deploy/backup.sh >> backups/backup.log 2>&1
set -eu
cd "$(dirname "$0")/.."
mkdir -p backups
file="backups/campus_loan-$(date +%Y%m%d-%H%M).sql.gz"
docker compose -f docker-compose.prod.yml exec -T mysql \
  sh -c 'exec mysqldump --single-transaction --routines -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' \
  | gzip > "$file"
# 14일이 지난 백업은 지웁니다. 중요한 백업은 서버 밖(내 PC, 클라우드 저장소)에도 복사해 두세요.
find backups -name 'campus_loan-*.sql.gz' -mtime +14 -delete
echo "백업 완료: $file"
