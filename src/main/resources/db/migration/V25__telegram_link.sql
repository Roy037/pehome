-- Telegram job alerts: the chat a candidate linked through the bot, and the one-time code in the link they open
ALTER TABLE users
    ADD COLUMN telegram_chat_id BIGINT NULL,
    ADD COLUMN telegram_link_token VARCHAR(64) NULL,
    ADD UNIQUE KEY uk_users_telegram_link_token (telegram_link_token);
