-- ================================================================
-- 门户图集与表单预警缺失表补齐
-- 生成日期: 2026-12-05
-- 来源：PO（含继承链）+ Mapper 注解 SQL + 现有库同名列类型惯例
-- 范围：前端 oa-web 实际在调的功能所依赖、但库中不存在的表
-- ================================================================

-- im_sys_message（PO: flowengine-im-infrastructure\src\main\java\org\flowengine\im\infrastructure\persistence\po\ImSysMessagePO.java）
CREATE TABLE IF NOT EXISTS im_sys_message (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,
    title VARCHAR(200),
    content TEXT,
    msg_type VARCHAR(20),
    read_flag SMALLINT,
    del_flag CHAR(1),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP
);

-- im_unread_count（PO: flowengine-im-api\src\main\java\org\flowengine\im\domain\ImUnreadCountPO.java）
CREATE TABLE IF NOT EXISTS im_unread_count (
    del_flag CHAR(1),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    remark VARCHAR(500),
    user_id BIGINT PRIMARY KEY,
    session_unread_count INTEGER,
    message_unread_count INTEGER,
    total_unread_count INTEGER,
    last_session_id VARCHAR(255),
    last_update_time TIMESTAMP
);
COMMENT ON COLUMN im_unread_count.user_id IS '用户ID';
COMMENT ON COLUMN im_unread_count.session_unread_count IS '会话未读消息数';
COMMENT ON COLUMN im_unread_count.message_unread_count IS '消息未读计数';
COMMENT ON COLUMN im_unread_count.total_unread_count IS '总未读消息数';
COMMENT ON COLUMN im_unread_count.last_session_id IS '最后会话ID';
COMMENT ON COLUMN im_unread_count.last_update_time IS '最后更新时间';

-- im_custom（PO: flowengine-im-infrastructure\src\main\java\org\flowengine\im\infrastructure\persistence\po\ImCustomPO.java）
CREATE TABLE IF NOT EXISTS im_custom (
    custom_list_id VARCHAR(64) PRIMARY KEY,
    photo VARCHAR(500),
    list_name VARCHAR(100),
    custom_list_url VARCHAR(200),
    url_type INTEGER,
    url_content TEXT,
    authority_management TEXT,
    authority_management_content VARCHAR(255),
    num VARCHAR(64),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
