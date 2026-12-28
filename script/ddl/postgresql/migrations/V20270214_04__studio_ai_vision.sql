-- 20261227-chenweihua STUDIO-AI-21 视觉输入与图片复刻：受管参考图资产登记表
-- 说明：只登记受管资产元信息（文件本体由受管存储承载，不把二进制/原图 base64 写入业务库）。
-- 幂等：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS / COMMENT ON 均可重复执行。

CREATE TABLE IF NOT EXISTS studio_vision_asset (
    id                 bigserial PRIMARY KEY,
    tenant_id          varchar(20)  NOT NULL DEFAULT '000000',
    project_id         bigint,
    owner_id           varchar(64)  NOT NULL,
    asset_name         varchar(255) NOT NULL,
    format             varchar(16)  NOT NULL,
    mime_type          varchar(64)  NOT NULL,
    file_size          bigint       NOT NULL,
    width              integer      NOT NULL,
    height             integer      NOT NULL,
    sha256             varchar(64)  NOT NULL,
    storage_ref        varchar(512) NOT NULL,
    exif_stripped      boolean      NOT NULL DEFAULT true,
    metadata_stripped  boolean      NOT NULL DEFAULT true,
    virus_scan_status  varchar(32)  NOT NULL DEFAULT 'CLEAN',
    status             varchar(16)  NOT NULL DEFAULT 'ACTIVE',
    create_by          varchar(64)  NOT NULL,
    create_time        timestamp    NOT NULL DEFAULT now(),
    update_by          varchar(64),
    update_time        timestamp    NOT NULL DEFAULT now(),
    del_flag           char(1)      NOT NULL DEFAULT '0'
);

-- 查询路径：同租户按 sha256 去重/复用
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_vision_asset_tenant_sha
    ON studio_vision_asset (tenant_id, sha256) WHERE del_flag = '0';
-- 查询路径：租户内按创建时间倒序（受管资产列表/审计）
CREATE INDEX IF NOT EXISTS idx_studio_vision_asset_tenant_time
    ON studio_vision_asset (tenant_id, create_time DESC);

COMMENT ON TABLE studio_vision_asset IS 'Studio 视觉复刻受管参考图资产：格式/尺寸/sha256/存储引用/EXIF 剥离/病毒扫描结论（不含原图 base64）';
COMMENT ON COLUMN studio_vision_asset.tenant_id IS '租户ID（隔离键）';
COMMENT ON COLUMN studio_vision_asset.format IS '校验后的真实格式：PNG / JPEG / WEBP（不接受 SVG）';
COMMENT ON COLUMN studio_vision_asset.storage_ref IS '受管存储引用（内容寻址路径，元数据已剥离）';
COMMENT ON COLUMN studio_vision_asset.exif_stripped IS '是否已剥离 EXIF 等元数据（上传侧强制剥离）';
COMMENT ON COLUMN studio_vision_asset.virus_scan_status IS '病毒扫描结论：CLEAN / BLOCKED（默认启发式实现）';
COMMENT ON COLUMN studio_vision_asset.status IS '资产状态：ACTIVE / BLOCKED';
