#!/bin/bash
# Бекап бази lionstore_app з MongoDB (Atlas) у /opt/lionstore/backups.
# Cron: щодня 03:15 (crontab ubuntu). Ротація — зберігаємо ~14 днів.
# Відновлення: docs/BACKUP.md у репозиторії.
set -u

ENV_FILE="/opt/lionstore/config.env"
BACKUP_DIR="/opt/lionstore/backups"
KEEP_DAYS=14

MONGO_URI="$(grep -E '^MONGO_URI=' "$ENV_FILE" | cut -d= -f2- | tr -d '"' | tr -d "'")"
DB="$(grep -E '^MONGO_DB=' "$ENV_FILE" | cut -d= -f2- | tr -d '"' | tr -d "'")"
DB="${DB:-lionstore_app}"

if [ -z "$MONGO_URI" ]; then
    echo "$(date '+%F %T') FAIL: MONGO_URI порожній у $ENV_FILE"
    exit 1
fi

mkdir -p "$BACKUP_DIR"
STAMP="$(date +%Y-%m-%d_%H%M)"
OUT="$BACKUP_DIR/${DB}_${STAMP}.gz"

mongodump --uri="$MONGO_URI" --db="$DB" --gzip --archive="$OUT" --quiet
RC=$?

if [ "$RC" -eq 0 ] && [ -s "$OUT" ]; then
    SIZE="$(du -h "$OUT" | cut -f1)"
    echo "$(date '+%F %T') OK $OUT ($SIZE)"
    find "$BACKUP_DIR" -name "${DB}_*.gz" -mtime +"$KEEP_DAYS" -delete
else
    echo "$(date '+%F %T') FAIL rc=$RC $OUT"
    [ -f "$OUT" ] && rm -f "$OUT"
    exit 1
fi
