-- ============================================================
-- FlowEngine IM模块 PostgreSQL 高级特性优化 SQL
-- ============================================================
-- 版本: v1.0
-- 日期: 2026-04-06
-- 编制人: FlowEngine AI
-- 说明: 充分利用 PostgreSQL 特有语法优化查询性能
-- 配合规范: tongyong/Java后台开发约束Skill.md 附录B
-- ============================================================

-- ============================================================
-- 1. 批量消息插入（使用 VALUES 列表 + UPSERT）
-- 配合规范: 附录B 第5条 - 批量插入
-- ============================================================

-- 批量插入消息内容（支持重复消息更新）
INSERT INTO im_msg_content (
    msg_id, from_id, to_user_id, msg_source_id, type, content,
    content_type, timestamp, read_state, msg_receive_type,
    msg_source_type, is_show, create_date
) VALUES
    (#{msgList[0].msgId}, #{msgList[0].fromId}, #{msgList[0].toUserId}, #{msgList[0].msgSourceId}, #{msgList[0].type}, #{msgList[0].content},
     #{msgList[0].contentType}, #{msgList[0].timestamp}, #{msgList[0].readState}, #{msgList[0].msgReceiveType},
     #{msgList[0].msgSourceType}, #{msgList[0].isShow}, #{msgList[0].createDate}),
    (#{msgList[1].msgId}, #{msgList[1].fromId}, #{msgList[1].toUserId}, #{msgList[1].msgSourceId}, #{msgList[1].type}, #{msgList[1].content},
     #{msgList[1].contentType}, #{msgList[1].timestamp}, #{msgList[1].readState}, #{msgList[1].msgReceiveType},
     #{msgList[1].msgSourceType}, #{msgList[1].isShow}, #{msgList[1].createDate}),
    (#{msgList[2].msgId}, #{msgList[2].fromId}, #{msgList[2].toUserId}, #{msgList[2].msgSourceId}, #{msgList[2].type}, #{msgList[2].content},
     #{msgList[2].contentType}, #{msgList[2].timestamp}, #{msgList[2].readState}, #{msgList[2].msgReceiveType},
     #{msgList[2].msgSourceType}, #{msgList[2].isShow}, #{msgList[2].createDate})
ON CONFLICT (msg_id) DO UPDATE SET
    content = EXCLUDED.content,
    timestamp = EXCLUDED.timestamp,
    read_state = EXCLUDED.read_state;

-- ============================================================
-- 2. 会话更新（使用 UPSERT）
-- 配合规范: 附录B 第6条 - UPSERT
-- ============================================================

-- 更新或插入会话（ON CONFLICT）
INSERT INTO layim_users (
    id, user_id, user_name, user_photo, to_user_id, to_user_name,
    to_user_photo, type, group_id, create_time, last_chat_time,
    is_top, un_read, not_disturb, is_show
) VALUES (
    #{session.id}, #{session.userId}, #{session.userName}, #{session.userPhoto}, #{session.toUserId}, #{session.toUserName},
    #{session.toUserPhoto}, #{session.type}, #{session.groupId}, #{session.createTime}, #{session.lastChatTime},
    #{session.isTop}, #{session.unRead}, #{session.notDisturb}, #{session.isShow}
)
ON CONFLICT (user_id, to_user_id, type) DO UPDATE SET
    last_chat_time = EXCLUDED.last_chat_time,
    un_read = layim_users.un_read + EXCLUDED.un_read,
    is_top = COALESCE(EXCLUDED.is_top, layim_users.is_top),
    is_show = COALESCE(EXCLUDED.is_show, layim_users.is_show);

-- ============================================================
-- 3. 消息撤回（使用时间约束 + 软删除）
-- 配合规范: 附录B 第4条 - 时间戳使用
-- ============================================================

-- 标记消息为已撤回（2分钟内可撤回）
UPDATE im_msg_content
SET is_show = 0,
    update_time = NOW()
WHERE msg_id = #{msgId}
  AND from_id = #{userId}
  AND timestamp > NOW() - INTERVAL '2 minutes';

-- 批量撤回消息
UPDATE im_msg_content
SET is_show = 0,
    update_time = NOW()
WHERE msg_id = ANY(#{msgIds})
  AND from_id = #{userId}
  AND timestamp > NOW() - INTERVAL '2 minutes';

-- ============================================================
-- 4. 会话未读数统计（使用窗口函数）
-- 配合规范: 附录B 第8条 - 窗口函数
-- ============================================================

-- 使用 COUNT 窗口函数统计会话未读数
SELECT
    cs.id,
    cs.user_id,
    cs.to_user_id,
    cs.un_read,
    COUNT(mc.msg_id) OVER (PARTITION BY mc.to_user_id) AS actual_unread,
    ROW_NUMBER() OVER (PARTITION BY mc.to_user_id ORDER BY MAX(mc.timestamp) DESC) AS rn
FROM layim_users cs
LEFT JOIN im_msg_content mc ON cs.to_user_id = mc.to_user_id
    AND mc.read_state = 0
    AND mc.is_show = 1
WHERE cs.user_id = #{userId}
GROUP BY cs.id, cs.user_id, cs.to_user_id, cs.un_read;

-- 会话未读总数（使用聚合窗口函数）
SELECT
    user_id,
    SUM(un_read) OVER (PARTITION BY user_id) AS total_unread,
    COUNT(*) OVER (PARTITION BY user_id) AS session_count,
    MAX(last_chat_time) OVER (PARTITION BY user_id) AS last_message_time
FROM layim_users
WHERE user_id = #{userId}
  AND is_show = 1;

-- ============================================================
-- 5. 群组成员排名（使用 RANK 窗口函数）
-- 配合规范: 附录B 第8条 - 窗口函数
-- ============================================================

-- 使用 RANK 窗口函数统计成员活跃度
SELECT
    gm.group_id,
    gm.user_id,
    gm.user_name,
    gm.user_avatar,
    gm.position,
    COUNT(mc.msg_id) AS msg_count,
    RANK() OVER (ORDER BY COUNT(mc.msg_id) DESC) AS activity_rank,
    PERCENT_RANK() OVER (ORDER BY COUNT(mc.msg_id) DESC) AS activity_percent
FROM im_group_user gm
LEFT JOIN im_msg_content mc ON gm.group_id = mc.msg_source_id
    AND mc.type = 'group'
    AND mc.timestamp > NOW() - INTERVAL '7 days'
WHERE gm.group_id = #{groupId}
  AND gm.delete_type = 0
GROUP BY gm.group_id, gm.user_id, gm.user_name, gm.user_avatar, gm.position;

-- 成员发言趋势（按天统计）
SELECT
    gm.user_id,
    gm.user_name,
    DATE_TRUNC('day', mc.timestamp) AS day,
    COUNT(*) AS msg_count,
    LAG(COUNT(*)) OVER (PARTITION BY gm.user_id ORDER BY DATE_TRUNC('day', mc.timestamp)) AS prev_day_count
FROM im_group_user gm
JOIN im_msg_content mc ON gm.group_id = mc.msg_source_id
    AND mc.type = 'group'
    AND mc.timestamp > NOW() - INTERVAL '30 days'
WHERE gm.group_id = #{groupId}
  AND gm.delete_type = 0
GROUP BY gm.user_id, gm.user_name, DATE_TRUNC('day', mc.timestamp)
ORDER BY day DESC, msg_count DESC;

-- ============================================================
-- 6. 消息统计（使用 FILTER 子句）
-- 配合规范: 附录B 第8条 - 窗口函数
-- ============================================================

-- 使用 GROUP BY + FILTER 统计
SELECT
    content_type,
    COUNT(*) AS total_count,
    COUNT(*) FILTER (WHERE timestamp > NOW() - INTERVAL '1 day') AS today_count,
    COUNT(*) FILTER (WHERE timestamp > NOW() - INTERVAL '1 week') AS week_count,
    COUNT(*) FILTER (WHERE timestamp > NOW() - INTERVAL '1 month') AS month_count
FROM im_msg_content
WHERE from_id = #{userId}
GROUP BY content_type;

-- 消息发送趋势
SELECT
    DATE_TRUNC('day', timestamp) AS day,
    content_type,
    COUNT(*) AS msg_count,
    AVG(LENGTH(content)) FILTER (WHERE content IS NOT NULL) AS avg_content_length
FROM im_msg_content
WHERE from_id = #{userId}
  AND timestamp > NOW() - INTERVAL '30 days'
GROUP BY DATE_TRUNC('day', timestamp), content_type
ORDER BY day DESC;

-- ============================================================
-- 7. 会话分页查询（使用 LIMIT/OFFSET）
-- 配合规范: 附录B 第4条 - 分页语法
-- ============================================================

-- PostgreSQL 分页（正确语法）
SELECT *
FROM layim_users
WHERE user_id = #{userId}
  AND is_show = 1
ORDER BY is_top DESC, last_chat_time DESC
LIMIT #{pageSize} OFFSET #{offset};

-- 分页查询会话消息历史
SELECT
    msg_id,
    from_id,
    to_user_id,
    content,
    content_type,
    timestamp,
    read_state,
    is_show
FROM im_msg_content
WHERE (from_id = #{userId} AND to_user_id = #{peerId})
   OR (from_id = #{peerId} AND to_user_id = #{userId})
  AND is_show = 1
ORDER BY timestamp DESC
LIMIT #{pageSize} OFFSET #{offset};

-- ============================================================
-- 8. 搜索历史分组统计（使用 ARRAY_AGG）
-- 配合规范: 附录B 第8条 - 聚合函数
-- ============================================================

-- 使用 ARRAY_AGG 聚合搜索关键词
SELECT
    user_id,
    ARRAY_AGG(DISTINCT search_keyword ORDER BY create_time DESC) AS recent_keywords,
    COUNT(*) AS search_count,
    COUNT(DISTINCT session_id) AS searched_sessions
FROM im_message_search_history
WHERE user_id = #{userId}
  AND create_time > NOW() - INTERVAL '30 days'
  AND del_flag = 0
GROUP BY user_id;

-- 搜索类型分布
SELECT
    user_id,
    search_type,
    COUNT(*) AS search_count,
    AVG(result_count) AS avg_results,
    ARRAY_AGG(search_keyword ORDER BY create_time DESC LIMIT 10) AS top_keywords
FROM im_message_search_history
WHERE user_id = #{userId}
  AND create_time > NOW() - INTERVAL '7 days'
  AND del_flag = 0
GROUP BY user_id, search_type;

-- ============================================================
-- 9. 热点缓存分析（使用 JSONB 函数）
-- 配合规范: 附录B 第3条 - JSONB
-- ============================================================

-- 分析热点缓存访问历史（JSONB 提取）
SELECT
    hotspot_id,
    cache_key,
    cache_type,
    hit_count,
    last_access_time,
    expire_time,
    (access_history::JSONB->>'recent_users') AS recent_users
FROM im_hotspot_cache
WHERE del_flag = 0
  AND (expire_time IS NULL OR expire_time > NOW())
ORDER BY hit_count DESC
LIMIT #{limit};

-- 更新热点缓存访问历史（JSONB 操作）
UPDATE im_hotspot_cache
SET hit_count = hit_count + 1,
    last_access_time = NOW(),
    access_history = jsonb_set(
        COALESCE(access_history::JSONB, '{}'),
        '{recent_users}',
        (access_history::JSONB->>'recent_users' || ',#{userId}')::JSONB
    )
WHERE cache_key = #{cacheKey}
  AND del_flag = 0;

-- ============================================================
-- 10. 递归查询（群组成员树形结构）
-- 配合规范: 附录B 第7条 - 递归查询
-- ============================================================

-- 查询用户的群组层级关系（通过群组创建链）
WITH RECURSIVE group_hierarchy AS (
    -- 基础查询：用户创建的群组
    SELECT
        group_id,
        group_name,
        create_user,
        create_time,
        0 AS level,
        ARRAY[group_id] AS path
    FROM im_group
    WHERE create_user = #{userId}
      AND del_flag = 0

    UNION ALL

    -- 递归查询：用户加入的群组
    SELECT
        g.group_id,
        g.group_name,
        g.create_user,
        g.create_time,
        gh.level + 1,
        gh.path || g.group_id
    FROM im_group g
    JOIN im_group_user gu ON g.group_id = gu.group_id
    JOIN group_hierarchy gh ON gu.user_id = #{userId}
    WHERE g.del_flag = 0
      AND gu.delete_type = 0
      AND NOT (g.group_id = ANY(gh.path))
)
SELECT DISTINCT
    group_id,
    group_name,
    create_user,
    level,
    array_length(path, 1) AS path_depth
FROM group_hierarchy
ORDER BY level, create_time DESC;

-- ============================================================
-- 11. 自动回复排名（使用 DENSE_RANK）
-- ============================================================

-- 热门自动回复排名
SELECT
    content_id,
    content_title,
    content_body,
    content_type,
    use_count,
    like_count,
    avg_score,
    DENSE_RANK() OVER (ORDER BY use_count DESC) AS use_rank,
    DENSE_RANK() OVER (ORDER BY avg_score DESC) AS score_rank,
    CASE
        WHEN avg_score >= 4.5 THEN 'excellent'
        WHEN avg_score >= 4.0 THEN 'good'
        WHEN avg_score >= 3.0 THEN 'average'
        ELSE 'poor'
    END AS quality_level
FROM im_reply_content
WHERE del_flag = 0
  AND is_enabled = 1
  AND use_count > 0
ORDER BY use_rank, score_rank;

-- ============================================================
-- 12. 关注关系分析（使用 CTE）
-- ============================================================

-- 获取用户互关列表
WITH user_attentions AS (
    SELECT from_id, to_user_id
    FROM im_attention_user
    WHERE from_id = #{userId}
      AND is_attention = 1
      AND is_show = 1
),
mutual_attentions AS (
    SELECT ua.to_user_id
    FROM user_attentions ua
    JOIN im_attention_user fb ON ua.to_user_id = fb.from_id
        AND fb.to_user_id = ua.from_id
        AND fb.is_attention = 1
        AND fb.is_show = 1
)
SELECT ma.to_user_id, u.user_name, u.user_avatar
FROM mutual_attentions ma
JOIN sys_user u ON ma.to_user_id = u.user_id
ORDER BY u.create_time DESC;

-- ============================================================
-- 13. 批量操作（使用批量 UPDATE）
-- ============================================================

-- 批量标记消息已读
UPDATE im_msg_content
SET read_state = 0,
    update_time = NOW()
WHERE to_user_id = #{userId}
  AND from_id = ANY(#{fromUserIds})
  AND read_state = 1
  AND is_show = 1;

-- 批量更新会话未读数
UPDATE layim_users
SET un_read = 0,
    update_time = NOW()
WHERE user_id = #{userId}
  AND to_user_id = ANY(#{peerIds});

-- 批量插入搜索历史
INSERT INTO im_message_search_history (
    search_id, user_id, search_keyword, search_type, session_id,
    session_type, result_count, search_duration, create_time, del_flag
)
SELECT
    gen_random_uuid()::VARCHAR,
    #{userId},
    keyword,
    'history',
    NULL,
    NULL,
    0,
    0,
    NOW(),
    0
FROM UNNEST(#{keywords}::VARCHAR[]) AS keyword
ON CONFLICT DO NOTHING;

-- ============================================================
-- 14. 条件索引优化（部分索引）
-- 配合规范: 07-高性能与高并发规范.md
-- ============================================================

-- 活跃消息的部分索引
CREATE INDEX IF NOT EXISTS idx_im_msg_content_active
ON im_msg_content(create_date DESC)
WHERE is_show = 1 AND delete_flag = 0;

-- 未读消息的部分索引
CREATE INDEX IF NOT EXISTS idx_im_msg_content_unread
ON im_msg_content(to_user_id, create_date DESC)
WHERE read_state = 0 AND is_show = 1;

-- 有效会话的部分索引
CREATE INDEX IF NOT EXISTS idx_layim_users_active
ON layim_users(user_id, is_top DESC, last_chat_time DESC)
WHERE is_show = 1;

-- 非禁言成员的部分索引
CREATE INDEX IF NOT EXISTS idx_im_group_user_active
ON im_group_user(group_id, create_date DESC)
WHERE delete_type = 0 AND is_estoppel = 0;

-- ============================================================
-- 15. 分析统计信息收集
-- ============================================================

ANALYZE im_msg_content;
ANALYZE layim_users;
ANALYZE im_group_user;
ANALYZE im_message_search_history;
ANALYZE im_hotspot_cache;
ANALYZE im_reply_content;
