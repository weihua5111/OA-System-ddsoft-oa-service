-- ============================================
-- 系统区域表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- 说明: 参照旧OA jeespring-framework Area实体
-- ============================================

-- ----------------------------
-- 区域表
-- ----------------------------
DROP TABLE IF EXISTS sys_area CASCADE;
CREATE TABLE sys_area (
    area_id           BIGINT PRIMARY KEY,
    parent_id         BIGINT NOT NULL DEFAULT 0,
    ancestors         VARCHAR(500) DEFAULT ''::VARCHAR,
    area_name         VARCHAR(100) NOT NULL DEFAULT ''::VARCHAR,
    order_num         INTEGER DEFAULT 0,
    area_code         VARCHAR(50) DEFAULT ''::VARCHAR,
    area_level        VARCHAR(10) DEFAULT ''::VARCHAR,
    area_type         VARCHAR(2) DEFAULT '1'::VARCHAR,
    status            VARCHAR(2) DEFAULT '0'::VARCHAR,
    del_flag          VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by         VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time       TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by         VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time       TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark            VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_area IS '系统区域表';
COMMENT ON COLUMN sys_area.area_type IS '区域类型（1=省，2=市，3=区/县）';
COMMENT ON COLUMN sys_area.status IS '区域状态（0=正常，1=停用）';

-- 创建序列并设置默认值
CREATE SEQUENCE IF NOT EXISTS seq_sys_area START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_area ALTER COLUMN area_id SET DEFAULT nextval('seq_sys_area'::regclass);

-- 索引
CREATE INDEX IF NOT EXISTS idx_sys_area_parent_id ON sys_area(parent_id);
CREATE INDEX IF NOT EXISTS idx_sys_area_ancestors ON sys_area(ancestors);
CREATE INDEX IF NOT EXISTS idx_sys_area_del_flag ON sys_area(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_area_area_code ON sys_area(area_code);
CREATE INDEX IF NOT EXISTS idx_sys_area_status ON sys_area(status);

-- 初始化省级区域数据（示例：部分省份）
INSERT INTO sys_area (area_id, parent_id, ancestors, area_name, order_num, area_code, area_level, area_type, status, create_by, create_time) VALUES
(1, 0, '1', '北京市', 1, '110000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(2, 0, '2', '天津市', 2, '120000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(3, 0, '3', '河北省', 3, '130000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(4, 0, '4', '山西省', 4, '140000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(5, 0, '5', '内蒙古自治区', 5, '150000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(6, 0, '6', '辽宁省', 6, '210000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(7, 0, '7', '吉林省', 7, '220000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(8, 0, '8', '黑龙江省', 8, '230000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(9, 0, '9', '上海市', 9, '310000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(10, 0, '10', '江苏省', 10, '320000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(11, 0, '11', '浙江省', 11, '330000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(12, 0, '12', '安徽省', 12, '340000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(13, 0, '13', '福建省', 13, '350000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(14, 0, '14', '江西省', 14, '360000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(15, 0, '15', '山东省', 15, '370000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(16, 0, '16', '河南省', 16, '410000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(17, 0, '17', '湖北省', 17, '420000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(18, 0, '18', '湖南省', 18, '430000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(19, 0, '19', '广东省', 19, '440000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(20, 0, '20', '广西壮族自治区', 20, '450000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(21, 0, '21', '海南省', 21, '460000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(22, 0, '22', '重庆市', 22, '500000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(23, 0, '23', '四川省', 23, '510000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(24, 0, '24', '贵州省', 24, '520000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(25, 0, '25', '云南省', 25, '530000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(26, 0, '26', '西藏自治区', 26, '540000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(27, 0, '27', '陕西省', 27, '610000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(28, 0, '28', '甘肃省', 28, '620000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(29, 0, '29', '青海省', 29, '630000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(30, 0, '30', '宁夏回族自治区', 30, '640000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP),
(31, 0, '31', '新疆维吾尔自治区', 31, '650000', '1', '1', '0', 'admin', CURRENT_TIMESTAMP);

-- 初始化北京市辖区
INSERT INTO sys_area (area_id, parent_id, ancestors, area_name, order_num, area_code, area_level, area_type, status, create_by, create_time) VALUES
(1101, 1, '1,1101', '东城区', 1, '110101', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(1102, 1, '1,1102', '西城区', 2, '110102', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(1103, 1, '1,1103', '朝阳区', 3, '110105', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(1104, 1, '1,1104', '丰台区', 4, '110106', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(1105, 1, '1,1105', '海淀区', 5, '110108', '2', '2', '0', 'admin', CURRENT_TIMESTAMP);

-- 初始化上海市辖区
INSERT INTO sys_area (area_id, parent_id, ancestors, area_name, order_num, area_code, area_level, area_type, status, create_by, create_time) VALUES
(3101, 9, '9,3101', '黄浦区', 1, '310101', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(3102, 9, '9,3102', '徐汇区', 2, '310104', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(3103, 9, '9,3103', '长宁区', 3, '310105', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(3104, 9, '9,3104', '静安区', 4, '310106', '2', '2', '0', 'admin', CURRENT_TIMESTAMP),
(3105, 9, '9,3105', '浦东新区', 5, '310115', '2', '2', '0', 'admin', CURRENT_TIMESTAMP);
