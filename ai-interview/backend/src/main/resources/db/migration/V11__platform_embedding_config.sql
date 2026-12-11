-- Shared knowledge indexes use one platform Embedding profile.
CREATE TABLE platform_embedding_config (
    id              BIGINT PRIMARY KEY,
    api_url         VARCHAR(500) NULL,
    api_key_cipher  VARCHAR(1000) NULL COMMENT 'AES-256-GCM ciphertext',
    model           VARCHAR(100) NULL,
    dimensions      INT NULL,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- The singleton row also serializes concurrent edits. Empty values use environment defaults.
INSERT INTO platform_embedding_config (id) VALUES (1);
