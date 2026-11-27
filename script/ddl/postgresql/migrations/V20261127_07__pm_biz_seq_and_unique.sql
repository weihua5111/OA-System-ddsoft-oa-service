-- 20261127-chenweihua：风险/问题/变更单号改为项目内序号，并补唯一索引。
-- 【为什么】原实现用「未删行数 + 1」生成单号：删除一条后再新建必然重号；
--   回收站恢复旧单号时也会与新建单号撞车。序号落 pm_project 且删除不回退，
--   配合唯一索引彻底杜绝重号。
ALTER TABLE pm_project ADD COLUMN IF NOT EXISTS risk_seq int DEFAULT 0;
ALTER TABLE pm_project ADD COLUMN IF NOT EXISTS issue_seq int DEFAULT 0;
ALTER TABLE pm_project ADD COLUMN IF NOT EXISTS change_seq int DEFAULT 0;

-- 按现存单号回填（逻辑删除的行也计入，避免恢复时与后续新号冲突）
UPDATE pm_project p
SET risk_seq = COALESCE((
        SELECT MAX(NULLIF(regexp_replace(r.risk_code, '\D', '', 'g'), '')::int)
        FROM pm_risk r WHERE r.project_id = p.id
    ), 0),
    issue_seq = COALESCE((
        SELECT MAX(NULLIF(regexp_replace(i.issue_code, '\D', '', 'g'), '')::int)
        FROM pm_issue i WHERE i.project_id = p.id
    ), 0),
    change_seq = COALESCE((
        SELECT MAX(NULLIF(regexp_replace(c.change_code, '\D', '', 'g'), '')::int)
        FROM pm_change c WHERE c.project_id = p.id
    ), 0);

CREATE UNIQUE INDEX IF NOT EXISTS uk_risk_project_id_risk_code
    ON pm_risk (project_id, risk_code) WHERE del_flag = '0' AND risk_code IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_issue_project_id_issue_code
    ON pm_issue (project_id, issue_code) WHERE del_flag = '0' AND issue_code IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_change_project_id_change_code
    ON pm_change (project_id, change_code) WHERE del_flag = '0' AND change_code IS NOT NULL;