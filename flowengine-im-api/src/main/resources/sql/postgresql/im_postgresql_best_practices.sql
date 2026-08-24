-- ============================================================
-- IM模块 PostgreSQL 开发规范
-- ============================================================
-- 版本: v1.0
-- 日期: 2026-04-06
-- 编制人: FlowEngine AI
-- 说明: IM模块 PostgreSQL 开发强制规范
-- 配合规范: tongyong/Java后台开发约束Skill.md 附录B
-- ============================================================

/*
 * ============================================================
 * IM模块 PostgreSQL 开发规范
 * ============================================================
 *
 * 【强制】所有IM模块开发人员必须严格遵守本规范
 *
 * 一、禁止模式（MySQL语法）
 * ---------------------------
 *
 * ❌ 禁止：MySQL风格的反引号
 *    SELECT `id`, `name` FROM `user`;  -- 错误
 *
 * ❌ 禁止：MySQL风格的DATETIME
 *    create_time DATETIME  -- 错误
 *
 * ❌ 禁止：LIMIT x, x（MySQL风格偏移量）
 *    SELECT * FROM user LIMIT 1, 100;  -- 错误
 *
 * ❌ 禁止：VARCHAR不指定长度
 *    content VARCHAR  -- 错误
 *
 * ❌ 禁止：REPLACE INTO
 *    REPLACE INTO table (...) VALUES (...)  -- 错误
 *
 * ❌ 禁止：使用IFNULL
 *    SELECT IFNULL(col, 0)  -- 错误
 *
 * ❌ 禁止：使用IF条件语句
 *    SELECT IF(col > 0, 'yes', 'no')  -- 错误
 *
 * ❌ 禁止：使用YEAR()、MONTH()等MySQL日期函数
 *    SELECT YEAR(create_time)  -- 错误
 *
 * 二、必须模式（PostgreSQL语法）
 * ------------------------------
 *
 * ✅ 必须：使用双引号（PostgreSQL标识符）
 *    SELECT "id", "name" FROM "user";
 *
 * ✅ 必须：使用TIMESTAMP WITH TIME ZONE
 *    create_time TIMESTAMP WITH TIME ZONE DEFAULT NOW()
 *    update_time TIMESTAMP WITH TIME ZONE
 *
 * ✅ 必须：使用LIMIT x OFFSET y分页
 *    SELECT * FROM user LIMIT 100 OFFSET 0;
 *
 * ✅ 必须：VARCHAR必须指定长度
 *    content VARCHAR(500)
 *
 * ✅ 必须：使用ON CONFLICT ... DO UPDATE（UPSERT）
 *    INSERT INTO table (id, name)
 *    VALUES (1, 'test')
 *    ON CONFLICT (id) DO UPDATE SET
 *        name = EXCLUDED.name;
 *
 * ✅ 必须：使用COALESCE代替IFNULL
 *    SELECT COALESCE(col, 0)
 *
 * ✅ 必须：使用CASE WHEN代替IF
 *    SELECT CASE WHEN col > 0 THEN 'yes' ELSE 'no' END
 *
 * ✅ 必须：使用DATE_TRUNC代替YEAR/MONTH
 *    SELECT DATE_TRUNC('month', create_time)
 *
 * 三、PostgreSQL特有功能（推荐使用）
 * -----------------------------------
 *
 * 1. BIGSERIAL（自增主键）
 *    id BIGSERIAL PRIMARY KEY  -- 推荐
 *    -- 而不是：id BIGINT AUTO_INCREMENT  -- MySQL风格
 *
 * 2. JSONB（存储灵活数据）
 *    config JSONB DEFAULT '{}'
 *    -- 索引：CREATE INDEX ON table USING GIN (config)
 *    -- 查询：config->>'key' 或 config->'key'
 *
 * 3. ARRAY（数组类型）
 *    tags TEXT[]  -- 数组字段
 *    -- 查询：'tag1' = ANY(tags)
 *    -- 聚合：ARRAY_AGG(column)
 *
 * 4. 批量插入（VALUES列表）
 *    INSERT INTO table (a, b) VALUES
 *        (1, 'a'),
 *        (2, 'b'),
 *        (3, 'c');
 *
 * 5. UPSERT（ON CONFLICT）
 *    INSERT INTO table (id, name)
 *    VALUES (1, 'new')
 *    ON CONFLICT (id) DO UPDATE SET
 *        name = EXCLUDED.name
 *    WHERE ...;
 *
 * 6. 递归查询（WITH RECURSIVE）
 *    WITH RECURSIVE tree AS (
 *        SELECT id, name, parent_id, 0 as level
 *        FROM table WHERE parent_id IS NULL
 *        UNION ALL
 *        SELECT t.id, t.name, t.parent_id, tree.level + 1
 *        FROM table t JOIN tree ON t.parent_id = tree.id
 *    )
 *    SELECT * FROM tree;
 *
 * 7. 窗口函数（RANK/ROW_NUMBER/COUNT等）
 *    SELECT
 *        name,
 *        COUNT(*) OVER (PARTITION BY type) as cnt,
 *        RANK() OVER (ORDER BY score DESC) as ranking
 *    FROM table;
 *
 * 8. FILTER子句
 *    SELECT
 *        type,
 *        COUNT(*) FILTER (WHERE status = 'active') as active_count
 *    FROM table
 *    GROUP BY type;
 *
 * 9. DATE_TRUNC（日期截断）
 *    DATE_TRUNC('day', timestamp)   -- 按天
 *    DATE_TRUNC('hour', timestamp)  -- 按小时
 *    DATE_TRUNC('week', timestamp)  -- 按周
 *
 * 10. 部分索引（条件索引）
 *     CREATE INDEX ON table (column) WHERE delete_flag = 0;
 *
 * 11. 覆盖索引（INCLUDE）
 *     CREATE INDEX ON table (user_id, create_time)
 *     INCLUDE (content, status);
 *
 * 12. UNNEST（数组转表）
 *     SELECT * FROM UNNEST(ARRAY['a','b','c']) AS t(value);
 *
 * 四、性能优化建议
 * -----------------
 *
 * 1. 使用覆盖索引减少回表
 *    CREATE INDEX idx_cover ON table (user_id, create_time DESC)
 *    INCLUDE (id, title, content);
 *
 * 2. 使用部分索引索引热点数据
 *    CREATE INDEX idx_active ON table (create_time DESC)
 *    WHERE status = 1;
 *
 * 3. 使用JSONB存储半结构化数据（支持索引）
 *    ALTER TABLE table ADD COLUMN config JSONB;
 *    CREATE INDEX idx_config ON table USING GIN (config);
 *    -- 支持的查询：config @> '{"key":"value"}'
 *
 * 4. 使用EXPLAIN ANALYZE分析查询计划
 *    EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT) SELECT ...;
 *
 * 5. 定期执行ANALYZE更新统计信息
 *    ANALYZE table_name;
 *
 * 五、IM模块特定规范
 * -------------------
 *
 * 1. 消息表（im_msg_content）
 *    - 必须使用 TIMESTAMP WITH TIME ZONE 存储时间
 *    - 必须使用 LIMIT ... OFFSET ... 分页
 *    - 推荐使用覆盖索引优化会话查询
 *    - 使用 ARRAY_AGG 统计用户消息类型
 *
 * 2. 会话表（layim_users）
 *    - 使用 ON CONFLICT 更新会话
 *    - 使用窗口函数统计未读数
 *    - 使用部分索引优化置顶会话查询
 *
 * 3. 群组表（im_group_user）
 *    - 使用递归查询获取群组成员树
 *    - 使用 RANK 窗口函数统计成员活跃度
 *    - 使用部分索引优化非禁言成员查询
 *
 * 4. 缓存表（im_hotspot_cache）
 *    - 使用 JSONB 存储访问历史
 *    - 使用条件索引优化过期数据清理
 *    - 使用 JSONB 操作函数更新缓存
 *
 * 六、代码审查检查清单
 * ---------------------
 *
 * [ ] 是否使用了反引号 `...`？
 * [ ] 是否使用了 LIMIT x, x 语法？
 * [ ] 是否使用了 DATETIME 类型？
 * [ ] 是否使用了 VARCHAR 不带长度？
 * [ ] 是否使用了 REPLACE INTO？
 * [ ] 是否使用了 IFNULL 而不是 COALESCE？
 * [ ] 是否使用了 IF 而不是 CASE WHEN？
 * [ ] 分页是否使用 LIMIT ... OFFSET？
 * [ ] 自增主键是否使用 BIGSERIAL？
 * [ ] 时间字段是否使用 TIMESTAMP WITH TIME ZONE？
 *
 * 七、违规示例与修正对照
 * -----------------------
 *
 * 错误写法                          正确写法
 * --------                          --------
 * `id`, `name`                      "id", "name"
 * DATETIME                          TIMESTAMP WITH TIME ZONE
 * LIMIT 1, 100                      LIMIT 100 OFFSET 1
 * VARCHAR                           VARCHAR(255)
 * REPLACE INTO                      INSERT ... ON CONFLICT
 * IFNULL(col, 0)                    COALESCE(col, 0)
 * IF(a > 0, 1, 0)                   CASE WHEN a > 0 THEN 1 ELSE 0 END
 * YEAR(t)                           DATE_TRUNC('year', t)
 * SELECT TOP 10                     LIMIT 10
 * NOW() + INTERVAL 1 DAY            NOW() + INTERVAL '1 day'
 *
 */

/*
 * ============================================================
 * 示例代码
 * ============================================================
 */

/*
-- 示例1：正确的消息查询（分页）
SELECT
    msg_id,
    from_id,
    to_user_id,
    content,
    content_type,
    timestamp
FROM im_msg_content
WHERE (from_id = #{userId} AND to_user_id = #{peerId})
   OR (from_id = #{peerId} AND to_user_id = #{userId})
  AND is_show = 1
ORDER BY timestamp DESC
LIMIT #{pageSize} OFFSET #{offset};
*/

/*
-- 示例2：正确的会话UPSERT
INSERT INTO layim_users (
    id, user_id, user_name, to_user_id, to_user_name,
    type, last_chat_time, un_read, is_show
) VALUES (
    #{id}, #{userId}, #{userName}, #{toUserId}, #{toUserName},
    #{type}, NOW(), #{unRead}, 1
)
ON CONFLICT (user_id, to_user_id, type) DO UPDATE SET
    last_chat_time = EXCLUDED.last_chat_time,
    un_read = layim_users.un_read + EXCLUDED.un_read;
*/

/*
-- 示例3：正确的窗口函数使用
SELECT
    gm.user_id,
    gm.user_name,
    COUNT(mc.msg_id) AS msg_count,
    RANK() OVER (ORDER BY COUNT(mc.msg_id) DESC) AS activity_rank,
    PERCENT_RANK() OVER (ORDER BY COUNT(mc.msg_id) DESC) AS activity_percent
FROM im_group_user gm
LEFT JOIN im_msg_content mc ON gm.group_id = mc.msg_source_id
    AND mc.timestamp > NOW() - INTERVAL '7 days'
WHERE gm.group_id = #{groupId}
  AND gm.delete_type = 0
GROUP BY gm.user_id, gm.user_name;
*/

/*
-- 示例4：正确的递归查询
WITH RECURSIVE group_tree AS (
    SELECT group_id, group_name, parent_id, 0 AS level
    FROM im_group WHERE parent_id IS NULL

    UNION ALL

    SELECT g.group_id, g.group_name, g.parent_id, gt.level + 1
    FROM im_group g
    JOIN group_tree gt ON g.parent_id = gt.group_id
)
SELECT * FROM group_tree;
*/
