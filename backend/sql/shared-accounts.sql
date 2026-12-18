-- Apply once before starting the shared-session backend on an existing database.
BEGIN;
SET LOCAL lock_timeout = '5s';
LOCK TABLE campus_accounts, platform_admins, campus_members IN ACCESS EXCLUSIVE MODE;

-- Hibernate may have created an empty destination before the upgrade.
DO $migration$
BEGIN
    IF to_regclass('accounts') IS NOT NULL THEN
        LOCK TABLE accounts IN ACCESS EXCLUSIVE MODE;
        IF EXISTS (SELECT 1 FROM accounts) THEN
            RAISE EXCEPTION 'Both identity tables are populated. Reconcile them before upgrading.';
        END IF;
        DROP TABLE accounts;
    END IF;
END
$migration$;

-- Renaming keeps the existing UUIDs and requester and membership foreign keys.
ALTER TABLE campus_accounts RENAME TO accounts;
ALTER TABLE accounts
    ADD COLUMN active boolean NOT NULL DEFAULT true,
    ADD COLUMN version bigint NOT NULL DEFAULT 0,
    ADD COLUMN updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP;
UPDATE accounts SET email_address = lower(trim(email_address));

INSERT INTO accounts (id, email_address, created_at)
SELECT gen_random_uuid(), lower(trim(email)), CURRENT_TIMESTAMP FROM platform_admins
ON CONFLICT (email_address) DO NOTHING;

ALTER TABLE platform_admins ADD COLUMN account_id uuid UNIQUE REFERENCES accounts(id);
UPDATE platform_admins p SET account_id = a.id
FROM accounts a WHERE a.email_address = lower(trim(p.email));
ALTER TABLE platform_admins ALTER COLUMN account_id SET NOT NULL;

ALTER TABLE campus_members RENAME COLUMN campus_account_id TO account_id;
ALTER TABLE campus_members ADD COLUMN active boolean NOT NULL DEFAULT true;
ALTER TABLE campus_members DROP CONSTRAINT IF EXISTS campus_members_role_check;
UPDATE campus_members SET role = 'STAFF' WHERE role = 'CAMPUS_STAFF';
ALTER TABLE campus_members ADD CONSTRAINT campus_members_role_check
    CHECK (role IN ('CAMPUS_ADMIN', 'STAFF', 'STUDENT'));
COMMIT;
