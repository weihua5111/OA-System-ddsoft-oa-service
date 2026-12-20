-- ============================================================================
-- 设备资产管理系统 F1 · IDC 赛道业务表（V20261222_01）
-- 为什么沿用 M1/M2/F0 列约定：雪花 ID / 显式 del_flag / 显式 revision / tenant_id /
-- 四审计列 / 无外键 / 部分索引带 WHERE del_flag='0' / 金额 numeric / 枚举 varchar。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT；DDL 全部 IF NOT EXISTS 保证幂等。
-- ============================================================================

-- 机柜；U 位容量与已用 U 位分离，分配时应用层校验不超容量
CREATE TABLE IF NOT EXISTS fe_asset_rack (
  id bigint NOT NULL,
  rack_code varchar(64) NOT NULL,
  rack_name varchar(128),
  location_id bigint,
  u_total int,
  power_limit_kw numeric(18,2),
  used_u int DEFAULT 0,
  status varchar(16) DEFAULT 'ACTIVE',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_rack IS '机柜；U 位容量与已用 U 位分离，分配时应用层校验不超容量';
COMMENT ON COLUMN fe_asset_rack.rack_code IS '机柜编码';
COMMENT ON COLUMN fe_asset_rack.rack_name IS '机柜名称';
COMMENT ON COLUMN fe_asset_rack.location_id IS '所属位置ID';
COMMENT ON COLUMN fe_asset_rack.u_total IS 'U 位总数';
COMMENT ON COLUMN fe_asset_rack.power_limit_kw IS '功率上限 kW';
COMMENT ON COLUMN fe_asset_rack.used_u IS '已用 U 位数';
COMMENT ON COLUMN fe_asset_rack.status IS '状态 ACTIVE/DISABLED';
COMMENT ON COLUMN fe_asset_rack.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_idc_rack_1 ON fe_asset_rack (tenant_id, rack_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_rack_1 ON fe_asset_rack (tenant_id, status) WHERE del_flag = '0';

-- 机柜 U 位占用；同机柜 u_start 唯一，释放走逻辑删
CREATE TABLE IF NOT EXISTS fe_asset_rack_unit (
  id bigint NOT NULL,
  rack_id bigint,
  u_start int,
  u_count int,
  asset_id bigint,
  device_name varchar(128),
  status varchar(16) DEFAULT 'OCCUPIED',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_rack_unit IS '机柜 U 位占用；同机柜 u_start 唯一，释放走逻辑删';
COMMENT ON COLUMN fe_asset_rack_unit.rack_id IS '机柜ID';
COMMENT ON COLUMN fe_asset_rack_unit.u_start IS '起始 U 位';
COMMENT ON COLUMN fe_asset_rack_unit.u_count IS '占用 U 位数';
COMMENT ON COLUMN fe_asset_rack_unit.asset_id IS '占用资产ID';
COMMENT ON COLUMN fe_asset_rack_unit.device_name IS '设备名称';
COMMENT ON COLUMN fe_asset_rack_unit.status IS '状态 OCCUPIED/FREE';
CREATE UNIQUE INDEX IF NOT EXISTS uk_idc_rack_unit_1 ON fe_asset_rack_unit (tenant_id, rack_id, u_start) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_rack_unit_1 ON fe_asset_rack_unit (tenant_id, rack_id) WHERE del_flag = '0';

-- IP 网段；CIDR 自研解析，网络地址/广播地址不参与分配
CREATE TABLE IF NOT EXISTS fe_asset_ip_subnet (
  id bigint NOT NULL,
  subnet_cidr varchar(64) NOT NULL,
  subnet_name varchar(128),
  gateway varchar(64),
  vlan_id int,
  ip_version varchar(16) DEFAULT 'IPV4',
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_ip_subnet IS 'IP 网段；CIDR 自研解析，网络地址/广播地址不参与分配';
COMMENT ON COLUMN fe_asset_ip_subnet.subnet_cidr IS '网段 CIDR';
COMMENT ON COLUMN fe_asset_ip_subnet.subnet_name IS '网段名称';
COMMENT ON COLUMN fe_asset_ip_subnet.gateway IS '网关';
COMMENT ON COLUMN fe_asset_ip_subnet.vlan_id IS 'VLAN ID';
COMMENT ON COLUMN fe_asset_ip_subnet.ip_version IS 'IP 版本 IPV4/IPV6';
COMMENT ON COLUMN fe_asset_ip_subnet.status IS '状态 ACTIVE/DISABLED';
CREATE UNIQUE INDEX IF NOT EXISTS uk_idc_ip_subnet_1 ON fe_asset_ip_subnet (tenant_id, subnet_cidr) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_ip_subnet_1 ON fe_asset_ip_subnet (tenant_id, status) WHERE del_flag = '0';

-- IP 地址；状态区分空闲/占用/预留/冲突，主 IP 每资产每网段唯一
CREATE TABLE IF NOT EXISTS fe_asset_ip_addr (
  id bigint NOT NULL,
  subnet_id bigint,
  ip varchar(64) NOT NULL,
  mac varchar(64),
  bind_asset_id bigint,
  bind_port varchar(64),
  is_primary int DEFAULT 0,
  status varchar(16) DEFAULT 'FREE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_ip_addr IS 'IP 地址；状态区分空闲/占用/预留/冲突，主 IP 每资产每网段唯一';
COMMENT ON COLUMN fe_asset_ip_addr.subnet_id IS '网段ID';
COMMENT ON COLUMN fe_asset_ip_addr.ip IS 'IP 地址';
COMMENT ON COLUMN fe_asset_ip_addr.mac IS 'MAC 地址';
COMMENT ON COLUMN fe_asset_ip_addr.bind_asset_id IS '绑定资产ID';
COMMENT ON COLUMN fe_asset_ip_addr.bind_port IS '绑定端口';
COMMENT ON COLUMN fe_asset_ip_addr.is_primary IS '是否主 IP 1/0';
COMMENT ON COLUMN fe_asset_ip_addr.status IS '状态 FREE/USED/RESERVED/CONFLICT';
CREATE UNIQUE INDEX IF NOT EXISTS uk_idc_ip_addr_1 ON fe_asset_ip_addr (tenant_id, subnet_id, ip) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_ip_addr_1 ON fe_asset_ip_addr (tenant_id, subnet_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_ip_addr_2 ON fe_asset_ip_addr (tenant_id, bind_asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_ip_addr_3 ON fe_asset_ip_addr (tenant_id, status) WHERE del_flag = '0';

-- 设备端口；端口与线缆解耦，线缆按端口 ID 引用
CREATE TABLE IF NOT EXISTS fe_asset_port (
  id bigint NOT NULL,
  asset_id bigint,
  port_name varchar(64),
  port_type varchar(32),
  speed varchar(32),
  mac varchar(64),
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_port IS '设备端口；端口与线缆解耦，线缆按端口 ID 引用';
COMMENT ON COLUMN fe_asset_port.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_port.port_name IS '端口名称';
COMMENT ON COLUMN fe_asset_port.port_type IS '端口类型';
COMMENT ON COLUMN fe_asset_port.speed IS '速率';
COMMENT ON COLUMN fe_asset_port.mac IS 'MAC 地址';
COMMENT ON COLUMN fe_asset_port.status IS '状态 ACTIVE/DISABLED';
CREATE INDEX IF NOT EXISTS idx_idc_port_1 ON fe_asset_port (tenant_id, asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_port_2 ON fe_asset_port (tenant_id, status) WHERE del_flag = '0';

-- 端口线缆；两端端口 ID，删除资产时容错不级联
CREATE TABLE IF NOT EXISTS fe_asset_cable (
  id bigint NOT NULL,
  from_port_id bigint,
  to_port_id bigint,
  cable_type varchar(32),
  length_m numeric(18,2),
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_cable IS '端口线缆；两端端口 ID，删除资产时容错不级联';
COMMENT ON COLUMN fe_asset_cable.from_port_id IS '起点端口ID';
COMMENT ON COLUMN fe_asset_cable.to_port_id IS '终点端口ID';
COMMENT ON COLUMN fe_asset_cable.cable_type IS '线缆类型';
COMMENT ON COLUMN fe_asset_cable.length_m IS '长度（米）';
COMMENT ON COLUMN fe_asset_cable.status IS '状态 ACTIVE/DISABLED';
CREATE INDEX IF NOT EXISTS idx_idc_cable_1 ON fe_asset_cable (tenant_id, from_port_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_cable_2 ON fe_asset_cable (tenant_id, to_port_id) WHERE del_flag = '0';

-- 拓扑节点；坐标为应用层持久化，边按资产 ID 引用容错
CREATE TABLE IF NOT EXISTS fe_asset_topo_node (
  id bigint NOT NULL,
  asset_id bigint,
  pos_x numeric(18,4),
  pos_y numeric(18,4),
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_topo_node IS '拓扑节点；坐标为应用层持久化，边按资产 ID 引用容错';
COMMENT ON COLUMN fe_asset_topo_node.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_topo_node.pos_x IS '画布 X 坐标';
COMMENT ON COLUMN fe_asset_topo_node.pos_y IS '画布 Y 坐标';
COMMENT ON COLUMN fe_asset_topo_node.status IS '状态 ACTIVE/DISABLED';
CREATE UNIQUE INDEX IF NOT EXISTS uk_idc_topo_node_1 ON fe_asset_topo_node (tenant_id, asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_topo_node_1 ON fe_asset_topo_node (tenant_id, status) WHERE del_flag = '0';

-- 拓扑边；引用资产 ID，删除资产不级联由前端按 ID 渲染
CREATE TABLE IF NOT EXISTS fe_asset_topo_edge (
  id bigint NOT NULL,
  from_asset_id bigint,
  to_asset_id bigint,
  edge_type varchar(32),
  label varchar(128),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_topo_edge IS '拓扑边；引用资产 ID，删除资产不级联由前端按 ID 渲染';
COMMENT ON COLUMN fe_asset_topo_edge.from_asset_id IS '起点资产ID';
COMMENT ON COLUMN fe_asset_topo_edge.to_asset_id IS '终点资产ID';
COMMENT ON COLUMN fe_asset_topo_edge.edge_type IS '边类型';
COMMENT ON COLUMN fe_asset_topo_edge.label IS '边标签';
CREATE INDEX IF NOT EXISTS idx_idc_topo_edge_1 ON fe_asset_topo_edge (tenant_id, from_asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_idc_topo_edge_2 ON fe_asset_topo_edge (tenant_id, to_asset_id) WHERE del_flag = '0';
