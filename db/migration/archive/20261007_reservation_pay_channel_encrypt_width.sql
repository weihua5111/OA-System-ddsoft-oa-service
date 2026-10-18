-- P2-26 支付渠道敏感字段加密所需的列宽修正
-- 20261007-chenweihua：加密方案落地的前置条件，不是可选项。
--
-- 为什么必须改：fe_rsv_pay_channel 原来按明文长度给的列宽，装不下密文。
-- AesStringTypeHandler 输出 base64(iv || ciphertext || tag)，
--   长度 = ceil((12 + 明文字节数 + 16) / 3) * 4
-- 即最坏约为明文的 1.37 倍（tag 占 16 字节，IV 占 12 字节，base64 本身再涨 4/3）。
-- 举例：merchant_no varchar(64)，填满 64 个 ASCII 字符 → 密文 (12+64+16)*4/3 = 123 字符，
-- 直接触发 value too long for type character varying(64)。
--
-- 为什么本地测不出来：密钥未配置时 handler 退化为明文写入，宽度刚好够；
-- 等运维在生产补上 RSV_PAY_CHANNEL_SECRET 的那一刻才炸，且是在用户保存支付配置时炸。
-- 这类「配置一改就失败」的坑必须在建表时就留够余量。
--
-- 取值口径：按「明文列宽 × 1.4 + 16 字节 tag 的 base64 余量」取整到 2 的幂附近，
-- 留出余量而不是刚好卡死——留一点余量是为了将来若改用IV 更长或 tag 更长的算法还能撑住。
-- merchant_no / app_id 实际长度远小于上限，这里是按上限算的保守值。

ALTER TABLE fe_rsv_pay_channel
    ALTER COLUMN merchant_no      TYPE varchar(256),
    ALTER COLUMN app_id            TYPE varchar(256),
    ALTER COLUMN cert_path         TYPE varchar(512),
    ALTER COLUMN private_key_path  TYPE varchar(512);

COMMENT ON COLUMN fe_rsv_pay_channel.merchant_no IS '商户号，加密存储（AES-256-GCM），任何 VO 不得回传原值';
COMMENT ON COLUMN fe_rsv_pay_channel.app_id IS '应用 ID，加密存储（AES-256-GCM），任何 VO 不得回传原值';
COMMENT ON COLUMN fe_rsv_pay_channel.cert_path IS '证书路径，加密存储（AES-256-GCM），任何 VO 不得回传原值';
COMMENT ON COLUMN fe_rsv_pay_channel.private_key_path IS '私钥路径，加密存储（AES-256-GCM），任何 VO 不得回传原值';
