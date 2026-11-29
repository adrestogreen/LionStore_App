# Бекапи LionStore (з 30.11.2026)

## Що робиться
- **Щодня о 03:15** (cron ubuntu на сервері 92.5.161.19): `mongodump` бази
  `lionstore_app` → `/opt/lionstore/backups/lionstore_app_<дата>_<час>.gz`
- Ротація: зберігаються бекапи за **14 днів** (старші видаляються автоматично)
- Лог: `/opt/lionstore/backups/backup.log`
- Скрипт: `/opt/lionstore/backup.sh` (джерело — `scripts/server/backup.sh` у репо)

## Перевірити бекапи вручну
```bash
ssh -i ~/.ssh/oracle_lionstore ubuntu@92.5.161.19 'ls -lh /opt/lionstore/backups/ && tail /opt/lionstore/backups/backup.log'
```

## Відновити базу (ОБЕРЕЖНО: замінює дані!)
```bash
# 1) скопіювати архів на сервер, потім:
ssh -i ~/.ssh/oracle_lionstore ubuntu@92.5.161.19
source <(grep -E '^MONGO_URI=' /opt/lionstore/config.env | cut -d= -f2- | sed 's/^/MONGO_URI=/')
mongorestore --uri="$MONGO_URI" --drop --gzip --archive=/opt/lionstore/backups/<ФАЙЛ>.gz --nsInclude='lionstore_app.*'
```
`--drop` спершу видаляє поточні колекції, потім заливає бекап. Без `--drop` —
заливає поверх (upsert), видалені пізніше записи не повернуться.

## Перевірити архів без заливу (dry-run)
```bash
mongorestore --uri="$MONGO_URI" --dryRun --gzip --archive=<ФАЙЛ>.gz --nsInclude='lionstore_app.*'
```

## Відоме обмеження
Бекапи живуть тільки на сервері Oracle (диск 41G вільний). Другий оф-сайт
копії — робиться вручну з ПК:
```bash
scp -i ~/.ssh/oracle_lionstore "ubuntu@92.5.161.19:/opt/lionstore/backups/<ФАЙЛ>.gz" backups/
```
⚠️ Це ТІЛЬКИ бекап даних. Заміна сервера/IP виносить і бекапи — тримай хоча б
одну свіжу копію поза сервером (папка `backups/` у репо-машині не комітиться).
