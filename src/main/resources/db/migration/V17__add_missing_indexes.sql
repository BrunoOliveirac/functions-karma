-- =====================================================================
-- V17: Índices faltantes em FKs/filtros frequentes, UNIQUE parcial em
--      users.email, clients.budget como BIGINT e notifications.read_at.
-- =====================================================================

-- 1. users: trocar UNIQUE global em email por UNIQUE parcial (apenas ativos)
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_email_key;

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email_active
    ON users (email)
    WHERE deleted_at IS NULL;

-- 2. tickets (não possui deleted_at; filtros por user_id, support_id, status e ordenação)
-- idx_tickets_status_created_at cobre tanto filtros só por status (regra do prefixo esquerdo)
-- quanto filtros por status ordenados por created_at DESC.
CREATE INDEX IF NOT EXISTS idx_tickets_user_id
    ON tickets (user_id);

CREATE INDEX IF NOT EXISTS idx_tickets_support_id
    ON tickets (support_id)
    WHERE support_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_tickets_status_created_at
    ON tickets (status, created_at DESC);

-- 3. projects (possui deleted_at)
CREATE INDEX IF NOT EXISTS idx_projects_user_id
    ON projects (user_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_projects_client_id
    ON projects (client_id)
    WHERE deleted_at IS NULL;

-- 4. sectors (possui deleted_at)
CREATE INDEX IF NOT EXISTS idx_sectors_user_id
    ON sectors (user_id)
    WHERE deleted_at IS NULL;

-- 5. clients (possui deleted_at; user_id já é coberto pelo prefixo esquerdo de idx_clients_user_email_active)
ALTER TABLE clients
    ALTER COLUMN budget TYPE BIGINT;

CREATE INDEX IF NOT EXISTS idx_clients_sector_id
    ON clients (sector_id)
    WHERE deleted_at IS NULL AND sector_id IS NOT NULL;

-- 6. notifications: substituir boolean read por read_at TIMESTAMPTZ + índice parcial para não lidas
ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS read_at TIMESTAMP WITH TIME ZONE NULL;

UPDATE notifications
SET read_at = COALESCE(updated_at, created_at)
WHERE read = TRUE
  AND read_at IS NULL;

ALTER TABLE notifications
    DROP COLUMN IF EXISTS read;

CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notifications (user_id)
    WHERE read_at IS NULL AND deleted_at IS NULL;

-- 7. user_members (UNIQUE (user_id, member_id) já indexa user_id primeiro)
CREATE INDEX IF NOT EXISTS idx_user_members_member_id
    ON user_members (member_id);

-- 8. project_members (UNIQUE (user_id, member_id, project_id) já indexa user_id primeiro)
-- (member_id, user_id) cobre tanto buscas só por member_id quanto WHERE member_id = ? AND user_id = ?
CREATE INDEX IF NOT EXISTS idx_project_members_member_user
    ON project_members (member_id, user_id);

CREATE INDEX IF NOT EXISTS idx_project_members_project_id
    ON project_members (project_id);

