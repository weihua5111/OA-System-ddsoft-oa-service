-- 20261121-chenweihua: 官方客户端设备凭据表
-- 只存公钥，绝不存私钥。challenge/防重放标记存 Redis，不入库。
-- 注意：已应用的 Flyway 迁移不可修改；本文件为新增迁移。

CREATE TABLE IF NOT EXISTS sys_device_credential (
  id              BIGINT PRIMARY KEY,
  device_key_id   VARCHAR(64)  NOT NULL UNIQUE,
  user_id         BIGINT,
  public_key      TEXT         NOT NULL,
  key_fp          VARCHAR(128) NOT NULL,
  signer_fp       VARCHAR(128),
  device_fp       VARCHAR(256),
  status          VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
  expire_time     TIMESTAMP,
  tenant_id       VARCHAR(64),
  create_time     TIMESTAMP DEFAULT now(),
  update_time     TIMESTAMP,
  del_flag        CHAR(1) DEFAULT '0'
);

CREATE INDEX IF NOT EXISTS idx_device_credential_status ON sys_device_credential (status, del_flag);
CREATE INDEX IF NOT EXISTS idx_device_credential_user ON sys_device_credential (user_id, del_flag);
