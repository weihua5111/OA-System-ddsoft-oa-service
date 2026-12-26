-- 20261226-chenweihua AI 治理台账（接入域登记 / FDE 场景台账）与维护权限码
-- 说明：两张表只承载「人工维护的元数据」（责任归属、阶段、风险上限、绑定关系）；
--       调用量、成功率等运行指标仍由 /action/stats、/workai/admin/usage 等既有契约派生，不落本表。
-- 幂等：建表 IF NOT EXISTS；权限码按 menu_id 或 perms 去重，不覆盖后台已调整的数据。

CREATE TABLE IF NOT EXISTS sys_ai_domain_registry (
    registry_id     bigserial PRIMARY KEY,
    tenant_id       varchar(20)  NOT NULL DEFAULT '000000',
    domain_code     varchar(64)  NOT NULL,
    system_name     varchar(128) NOT NULL,
    dept_name       varchar(128),
    biz_owner       varchar(64),
    tech_owner      varchar(64),
    stage           varchar(24)  NOT NULL DEFAULT 'PLANNING',
    max_risk        varchar(8)   NOT NULL DEFAULT 'L1',
    access_modes    varchar(128),
    data_scope      varchar(24)  NOT NULL DEFAULT 'TENANT',
    sensitive_level varchar(24)  NOT NULL DEFAULT 'INTERNAL',
    allow_external  boolean      NOT NULL DEFAULT false,
    qps_limit       integer,
    daily_quota     integer,
    effective_from  date,
    effective_to    date,
    remark          varchar(500),
    created_by      bigint,
    updated_by      bigint,
    created_at      timestamp DEFAULT now(),
    updated_at      timestamp DEFAULT now(),
    UNIQUE (tenant_id, domain_code)
);
CREATE INDEX IF NOT EXISTS idx_ai_domain_registry_stage ON sys_ai_domain_registry (tenant_id, stage, registry_id DESC);

CREATE TABLE IF NOT EXISTS sys_ai_fde_scene (
    scene_id            bigserial PRIMARY KEY,
    tenant_id           varchar(20)  NOT NULL DEFAULT '000000',
    scene_code          varchar(64)  NOT NULL,
    scene_name          varchar(128) NOT NULL,
    description         varchar(500),
    domain_code         varchar(64)  NOT NULL,
    stage               varchar(24)  NOT NULL DEFAULT 'REQUIREMENT',
    agent_code          varchar(128),
    agent_version       varchar(32),
    asset_refs          varchar(500),
    fde_owner           varchar(64),
    biz_owner           varchar(64),
    pilot_scope         varchar(128),
    requires_approval   boolean      NOT NULL DEFAULT false,
    target_calls        integer,
    target_success_rate integer,
    published_at        timestamp,
    remark              varchar(500),
    created_by          bigint,
    updated_by          bigint,
    created_at          timestamp DEFAULT now(),
    updated_at          timestamp DEFAULT now(),
    UNIQUE (tenant_id, scene_code)
);
CREATE INDEX IF NOT EXISTS idx_ai_fde_scene_domain ON sys_ai_fde_scene (tenant_id, domain_code, stage, scene_id DESC);

-- 维护权限码：挂在「运营概览」(1992000000000001002) 下，由管理员在角色管理中授予管理员与 FDE 团队。
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1992000000000009002::bigint, '接入域维护'::varchar, 1992000000000001002::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'ai:registry:edit'::varchar, '#'::varchar, 1, NOW(),
       'AI 系统接入台账：新增/编辑接入域登记（/ai/governance/domains）'::varchar, 20, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009002 OR m.perms = 'ai:registry:edit'
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1992000000000009003::bigint, 'FDE 场景维护'::varchar, 1992000000000001002::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'ai:fde:edit'::varchar, '#'::varchar, 1, NOW(),
       'FDE 场景台账：新增/编辑场景与资产绑定（/ai/governance/scenes）'::varchar, 21, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009003 OR m.perms = 'ai:fde:edit'
);
