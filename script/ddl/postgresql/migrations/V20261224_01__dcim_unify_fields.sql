-- 20261224_01 DCIM 专业化补齐：单一主数据（fe_asset_rack / fe_dcim_device_ext）补充大型自用机房必需字段。
-- 约束：仅增量、可重复执行（IF NOT EXISTS）；不新建与 fe_asset_* 重复的机柜/空间表。

ALTER TABLE fe_asset_rack
    ADD COLUMN IF NOT EXISTS weight_limit_kg NUMERIC(18, 2),
    ADD COLUMN IF NOT EXISTS row_no VARCHAR(32),
    ADD COLUMN IF NOT EXISTS col_no INTEGER,
    ADD COLUMN IF NOT EXISTS orientation VARCHAR(16) DEFAULT 'front';

COMMENT ON COLUMN fe_asset_rack.weight_limit_kg IS '机柜承重上限(kg)';
COMMENT ON COLUMN fe_asset_rack.row_no IS '所在列/排编码，用于机房平面图';
COMMENT ON COLUMN fe_asset_rack.col_no IS '列内序号，用于机房平面图';
COMMENT ON COLUMN fe_asset_rack.orientation IS '朝向：front/back';

ALTER TABLE fe_dcim_device_ext
    ADD COLUMN IF NOT EXISTS serial_no VARCHAR(128),
    ADD COLUMN IF NOT EXISTS mgmt_ip VARCHAR(64),
    ADD COLUMN IF NOT EXISTS bmc_ip VARCHAR(64),
    ADD COLUMN IF NOT EXISTS business_system VARCHAR(128),
    ADD COLUMN IF NOT EXISTS department VARCHAR(128);

COMMENT ON COLUMN fe_dcim_device_ext.serial_no IS '设备序列号(SN)';
COMMENT ON COLUMN fe_dcim_device_ext.mgmt_ip IS '业务管理IP';
COMMENT ON COLUMN fe_dcim_device_ext.bmc_ip IS '带外管理IP(BMC/iDRAC/iLO)';
COMMENT ON COLUMN fe_dcim_device_ext.business_system IS '归属业务系统';
COMMENT ON COLUMN fe_dcim_device_ext.department IS '归属部门';

CREATE INDEX IF NOT EXISTS idx_asset_rack_row_col ON fe_asset_rack (tenant_id, row_no, col_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_device_rack ON fe_dcim_device_ext (tenant_id, rack_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_device_status ON fe_dcim_device_ext (tenant_id, status) WHERE del_flag = '0';