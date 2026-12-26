-- D1-10-01 记忆合流：fe_ai_memory（个人记忆）并入 sys_memory_entry（Memory Fabric 统一表）
-- 目标：消除“两套记忆并存”，统一以 sys_memory_entry 为唯一读写底座；
--      fe_ai_memory 保留为只读历史表（应用层不再写入），便于回滚与审计。
-- 幂等：按 memory_key = 'legacy:' || fe_ai_memory.id 判重，可重复执行。

INSERT INTO sys_memory_entry
    (tenant_id, memory_type, subject_id, memory_key, content, summary, confidence, source,
     version, status, created_at, updated_at)
SELECT
    m.tenant_id,
    CASE upper(m.category)
        WHEN 'PREF' THEN 'SEMANTIC'
        WHEN 'FACT' THEN 'SEMANTIC'
        WHEN 'TASK' THEN 'WORK'
        WHEN 'FLOW' THEN 'PROCEDURAL'
        WHEN 'EVENT' THEN 'EPISODIC'
        WHEN 'ORG' THEN 'ORG'
        ELSE 'SEMANTIC'
    END,
    m.user_id::varchar,
    'legacy:' || m.id::varchar,
    m.content,
    left(m.content, 120),
    0.8000,
    'fe_ai_memory:' || coalesce(m.category, 'PREF') || ':' || coalesce(m.source, 'MANUAL'),
    1,
    CASE
        WHEN m.del_flag = '1' THEN 'DELETED'
        WHEN m.enabled = '1' THEN 'ACTIVE'
        ELSE 'DISABLED'
    END,
    coalesce(m.create_time, now()),
    coalesce(m.update_time, m.create_time, now())
FROM fe_ai_memory m
WHERE NOT EXISTS (
    SELECT 1 FROM sys_memory_entry e
    WHERE e.tenant_id = m.tenant_id
      AND e.memory_key = 'legacy:' || m.id::varchar
);

CREATE INDEX IF NOT EXISTS idx_memory_legacy_key ON sys_memory_entry (tenant_id, memory_key);

COMMENT ON TABLE fe_ai_memory IS 'DEPRECATED（D1-10-01 合流）：个人记忆已并入 sys_memory_entry，本表仅保留历史数据，应用层不再读写。';
