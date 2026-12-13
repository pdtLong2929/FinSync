# PostgreSQL durability and recovery

This project treats PostgreSQL 16 as the authoritative durable store for confirmed financial writes. All writes that can affect wallet balances, group debts, or budget usage must be acknowledged only after the database transaction commits successfully.

## Commit semantics

- Financial service writes use Spring-managed transactions. The controller returns success only after the service transaction has committed.
- Retries reuse the same request ID; a different payload for the same ID is rejected as a conflict.
- PostgreSQL `synchronous_commit` must remain enabled, and the database host must honor WAL fsync requests. Do not acknowledge successful writes if the database reports a failed commit.

## Creating and verifying a backup

Run backups from a trusted host with `pg_dump` 16 or newer. Keep the backup outside the database host and restrict access because it contains financial data.

```sh
umask 077
BACKUP_FILE="finsync-$(date -u +%Y%m%dT%H%M%SZ).dump"
pg_dump --format=custom --no-owner --no-acl "$DATABASE_URL" --file="$BACKUP_FILE"
pg_restore --list "$BACKUP_FILE" >/dev/null
```

Retain backups according to the deployment's recovery-point and retention policy. This repository does not configure a scheduled backup job or off-host backup storage.

## Restore rehearsal

Restore into a newly created, empty disposable database. Never use a production URL for a rehearsal.

```sh
createdb --maintenance-db="$MAINTENANCE_DATABASE_URL" "$RESTORE_DATABASE_NAME"
pg_restore --exit-on-error --no-owner --no-acl \
  --dbname="$RESTORE_DATABASE_URL" "$BACKUP_FILE"
```

After restoring, verify the Flyway version, wallet balances, transaction counts, group debt totals, and that representative confirmed transactions remain present. Keep the restored database isolated until all checks pass. Record the backup timestamp, restore duration, and query results before authorizing traffic to a recovered system.

## Recovery procedure

1. Stop application traffic and prevent further writes to the failed database.
2. Select a verified backup and, when configured, restore archived WAL to the required recovery point.
3. Reconcile the application version and migration state against `src/backend/src/main/resources/db/migration`.
4. Validate confirmed transactions and their derived wallet/group totals before allowing traffic to resume.

## SC-011 deployment requirement

A periodic `pg_dump` alone cannot guarantee recovery of commits made after its snapshot. The repository does not configure continuous WAL archiving, point-in-time recovery, or synchronous replication, and it has no separate authoritative operation log from which missing commits can safely be replayed. A deployment claiming SC-011 must configure and rehearse off-host WAL archiving or synchronous failover with an explicit recovery-point objective. The backup/restore commands above support recovery testing but are not evidence that a production recovery rehearsal has passed.
