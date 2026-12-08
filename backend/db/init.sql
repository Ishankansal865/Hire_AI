-- One-time PostgreSQL setup for HireAI. Run as the "postgres" superuser:
--   psql -U postgres -h localhost -f backend/db/init.sql
-- Safe to run again: it creates what is missing and fixes ownership of what already exists.
-- Tables are created automatically by the backend on first start.

-- 1. Login role used by the backend (user hireai / password hireai)
DO $$
BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'hireai') THEN
    CREATE ROLE hireai LOGIN PASSWORD 'hireai';
  END IF;
END
$$;
ALTER ROLE hireai WITH LOGIN PASSWORD 'hireai';

-- 2. The database, owned by hireai
SELECT 'CREATE DATABASE hireai OWNER hireai'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'hireai')\gexec
ALTER DATABASE hireai OWNER TO hireai;

-- 3. Let hireai create tables (PostgreSQL 15+ no longer allows this by default)
\connect hireai
ALTER SCHEMA public OWNER TO hireai;
GRANT ALL ON SCHEMA public TO hireai;

\echo
\echo HireAI database is ready: database hireai, user hireai, password hireai.
