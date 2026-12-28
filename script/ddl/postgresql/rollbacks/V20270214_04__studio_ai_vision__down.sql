-- 20261227-chenweihua STUDIO-AI-21 回滚：移除视觉复刻受管参考图资产登记表
-- 可重复执行（IF EXISTS）。

DROP INDEX IF EXISTS idx_studio_vision_asset_tenant_time;
DROP INDEX IF EXISTS uk_studio_vision_asset_tenant_sha;
DROP TABLE IF EXISTS studio_vision_asset;
