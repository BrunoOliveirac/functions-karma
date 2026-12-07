CREATE TABLE IF NOT EXISTS chats (
    id UUID PRIMARY KEY,
    type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    ticket_id UUID,
    direct_key VARCHAR(100),
    last_message_at TIMESTAMP WITH TIME ZONE,
    last_message_preview TEXT,
    closed_at TIMESTAMP WITH TIME ZONE,
    closed_by_id UUID,
    close_reason VARCHAR(30),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_chats_ticket_id UNIQUE (ticket_id),
    CONSTRAINT uq_chats_direct_key UNIQUE (direct_key),
    CONSTRAINT fk_chats_ticket
        FOREIGN KEY (ticket_id)
        REFERENCES tickets(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_chats_closed_by
        FOREIGN KEY (closed_by_id)
        REFERENCES users(id)
        ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_chats_type_status_last_msg
    ON chats (type, status, last_message_at DESC);

CREATE TABLE IF NOT EXISTS chat_participants (
    id UUID PRIMARY KEY,
    chat_id UUID NOT NULL,
    user_id UUID NOT NULL,
    unread_count INTEGER NOT NULL DEFAULT 0,
    last_read_at TIMESTAMP WITH TIME ZONE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_chat_participant UNIQUE (chat_id, user_id),
    CONSTRAINT fk_chat_participants_chat
        FOREIGN KEY (chat_id)
        REFERENCES chats(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_chat_participants_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_chat_participants_user_unread
    ON chat_participants (user_id, unread_count);

CREATE TABLE IF NOT EXISTS chat_messages (
    id UUID PRIMARY KEY,
    chat_id UUID NOT NULL,
    sender_id UUID,
    reply_to_message_id UUID,
    kind VARCHAR(30) NOT NULL DEFAULT 'TEXT',
    system_code VARCHAR(60),
    text TEXT,
    image TEXT,
    audio TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_chat_messages_chat
        FOREIGN KEY (chat_id)
        REFERENCES chats(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_chat_messages_sender
        FOREIGN KEY (sender_id)
        REFERENCES users(id)
        ON DELETE SET NULL,
    CONSTRAINT fk_chat_messages_reply_to
        FOREIGN KEY (reply_to_message_id)
        REFERENCES chat_messages(id)
        ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_chat_messages_chat_created
    ON chat_messages (chat_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_chat_messages_reply_to
    ON chat_messages (reply_to_message_id);

