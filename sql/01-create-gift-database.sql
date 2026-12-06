-- Also run explicitly on existing local PostgreSQL volumes before gift-service.
-- Keep this session lock across CREATE DATABASE, which cannot run in a transaction.
SELECT pg_advisory_lock(hashtext('javasite-gift-db-init'));
SELECT format('CREATE DATABASE %I OWNER %I', 'gift_db', current_user)
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'gift_db')
\gexec
SELECT pg_advisory_unlock(hashtext('javasite-gift-db-init'));
