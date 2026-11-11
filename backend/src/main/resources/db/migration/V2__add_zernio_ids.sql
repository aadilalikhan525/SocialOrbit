-- Migration V2: Add Zernio Profile ID to users and Zernio Account ID to social_accounts

-- 1. Store the unique Zernio profile identifier per SocialOrbit user
ALTER TABLE users ADD COLUMN IF NOT EXISTS zernio_profile_id VARCHAR(255);

-- 2. Store the unique Zernio account identifier (_id) per connected social channel
ALTER TABLE social_accounts ADD COLUMN IF NOT EXISTS zernio_account_id VARCHAR(255);

-- 3. Index to accelerate lookups during Zernio account synchronization and disconnection
CREATE INDEX IF NOT EXISTS idx_social_accounts_zernio_id ON social_accounts(zernio_account_id);
