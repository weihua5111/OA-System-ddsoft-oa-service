package org.flowengine.appfa.compat.service;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa IM 底层动作（自 srjeeping LayimDataController/MessageController 的
 * 写路径提炼）：消息入库、会话窗口维护、未读计数。
 * 数据表沿用新库既有 im_msg_content / layim_users / im_msg_content_read（本次重建）/
 * im_group / im_group_user，列名与旧后台一致，保证 oa-service 原生 IM 模块后续可无缝读取这批消息。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class FaImService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    /** layim_users.id 无序列默认：epoch(µs)*1000+随机 生成单调 bigint（与旧 varchar 主键不同源，需自造） */
    private long nextSessionId() {
        return System.currentTimeMillis() * 1000L + (long) (Math.random() * 1000);
    }

    /**
     * 消息入库：写 im_msg_content 并维护双方 layim_users 会话。
     * extra_data（jsonb）存 cid/fileName/fileSize/contenturl 等扩展字段，
     * 历史查询时平铺回消息项。
     *
     * @return 新消息 msgId
     */
    public String saveMessage(String fromId, String toIdOrGroupId, String type,
                              String content, String contentType, String cid,
                              Map<String, Object> extras) {
        return saveMessage(IdUtil.fastSimpleUUID(), fromId, toIdOrGroupId, type,
            content, contentType, cid, extras);
    }

    /**
     * 20261027-chenweihua：显式 msgId 的消息入库（跨端桥接专用）。
     * <p>PC 端原生 IM 发出的消息同步到 appfa 时沿用原生 msgId，保证两端历史按同一 ID 对齐；
     * msgId 已存在则整条跳过（事件重投时幂等），绝不重复累加未读。</p>
     */
    public String saveMessage(String msgId, String fromId, String toIdOrGroupId, String type,
                              String content, String contentType, String cid,
                              Map<String, Object> extras) {
        boolean isGroup = "group".equals(type);
        Integer exists = jdbcTemplate.queryForObject(
            "select count(*) from im_msg_content where msg_id = ?", Integer.class, msgId);
        if (exists != null && exists > 0) {
            log.debug("[FaImService] 消息已存在，跳过桥接写入: msgId={}", msgId);
            return msgId;
        }
        String toUserId = isGroup ? null : toIdOrGroupId;
        String msgSourceId = isGroup ? toIdOrGroupId : null;

        Map<String, Object> extra = new LinkedHashMap<>();
        if (cid != null) {
            extra.put("cid", cid);
        }
        if (extras != null) {
            extra.putAll(extras);
        }
        String extraJson;
        try {
            extraJson = objectMapper.writeValueAsString(extra);
        } catch (Exception e) {
            extraJson = "{}";
        }

        java.sql.Timestamp now = new java.sql.Timestamp(System.currentTimeMillis());
        jdbcTemplate.update(
            "insert into im_msg_content (msg_id, from_id, to_user_id, msg_source_id, type, content, content_type, "
            + "\"timestamp\", read_state, msg_receive_type, msg_source_type, is_show, create_date, extra_data, tenant_id) "
            + "values (?,?,?,?,?,?,?,?,1,0,2,'0',?,?::jsonb,'000000')",
            msgId, fromId, toUserId, msgSourceId, type, content, contentType, now, now, extraJson);

        Map<String, Object> fromInfo = userInfo(fromId);
        if (isGroup) {
            // 群聊：给全部成员（除发送者）各 upsert 一个会话并累未读；
            // 会话行的 to_user_id 是群ID（旧 layim_users 口径：type='2'/group 时 toUserId=groupId），不是发送者
            java.util.List<String> memberIds = groupMemberIds(toIdOrGroupId);
            String groupDisplayName = jdbcTemplate.query(
                "select group_name from im_group where group_id = ?", rs -> rs.next() ? rs.getString(1) : null, toIdOrGroupId);
            String groupAvatar = jdbcTemplate.query(
                "select group_avatar from im_group where group_id = ?", rs -> rs.next() ? rs.getString(1) : null, toIdOrGroupId);
            for (String memberId : memberIds) {
                if (fromId.equals(memberId)) {
                    continue;
                }
                upsertSession(memberId, toIdOrGroupId, "group", toIdOrGroupId, content, true,
                    groupDisplayName, groupAvatar);
            }
            // 发送者自己的群会话也刷新（不累未读）
            upsertSession(fromId, toIdOrGroupId, "group", toIdOrGroupId, content, false,
                groupDisplayName, groupAvatar);
        } else {
            // 私聊：接收方会话 +未读，发送方会话刷新
            upsertSession(toIdOrGroupId, fromId, type, null, content, true,
                str(fromInfo.get("name")), str(fromInfo.get("photo")));
            Map<String, Object> toInfo = userInfo(toIdOrGroupId);
            upsertSession(fromId, toIdOrGroupId, type, null, content, false,
                str(toInfo.get("name")), str(toInfo.get("photo")));
        }
        return msgId;
    }

    /**
     * 群成员ID列表（含发送者）。SSE 实时广播与群会话未读落库共用，避免两处 SQL 口径漂移。
     */
    public java.util.List<String> groupMemberIds(String groupId) {
        return jdbcTemplate.queryForList(
            "select cast(user_id as varchar) from im_group_user where group_id = ? and delete_type = '0'",
            String.class, groupId);
    }

    /**
     * 会话窗口 upsert。
     * 行语义（对齐旧 layim_users）：user_id=会话归属者，to_user_id=对方（群时为群ID），
     * type 存 'friend'/'group'（appfa 前端把 type==='group' 当群，其余归正为 friend）。
     *
     * @param incUnread 是否给该归属者会话未读+1
     */
    public void upsertSession(String ownerId, String peerId, String type, String groupId,
                              String lastContent, boolean incUnread,
                              String peerName, String peerPhoto) {
        String preview = lastContent == null ? "" :
            (lastContent.length() > 60 ? lastContent.substring(0, 60) : lastContent);
        Integer exists = jdbcTemplate.queryForObject(
            "select count(*) from layim_users where user_id = ? and to_user_id = ? and type = ?",
            Integer.class, ownerId, peerId, type);
        if (exists == null || exists == 0) {
            Map<String, Object> me = userInfo(ownerId);
            jdbcTemplate.update(
                "insert into layim_users (id, user_id, user_name, user_photo, to_user_id, to_user_name, to_user_photo, "
                + "type, group_id, create_time, last_chat_time, un_read, not_disturb, tenant_id) "
                + "values (?,?,?,?,?,?,?,?,?,now(),now(),?, '0', '000000')",
                nextSessionId(), ownerId, str(me.get("name")), str(me.get("photo")),
                peerId, peerName, peerPhoto, type, groupId, incUnread ? 1 : 0);
        } else {
            if (incUnread) {
                // 免打扰会话也计数（角标计算由前端按 notDisturb 决定展示形态，旧行为一致）
                jdbcTemplate.update(
                    "update layim_users set un_read = coalesce(un_read,0) + 1, last_chat_time = now(), "
                    + "last_msg_preview = ?, to_user_name = ?, to_user_photo = ? "
                    + "where user_id = ? and to_user_id = ? and type = ?",
                    preview, peerName, peerPhoto, ownerId, peerId, type);
            } else {
                jdbcTemplate.update(
                    "update layim_users set last_chat_time = now(), last_msg_preview = ? "
                    + "where user_id = ? and to_user_id = ? and type = ?",
                    preview, ownerId, peerId, type);
            }
        }
    }

    /** 用户概要（id→name/photo），photo 走 fa_user_profile 优先，回落 avatar oss url。
     *  LinkedHashMap 承接：头像/昵称为 null 时 Map.of 会直接 NPE（大量用户没头像） */
    public Map<String, Object> userInfo(String userId) {
        if (userId == null || !userId.matches("\\d{1,19}")) {
            return Map.of();
        }
        Map<String, Object> m = jdbcTemplate.query(
            "select cast(u.user_id as varchar) as id, u.nick_name as name, "
            + "coalesce(p.photo, o.url) as photo "
            + "from sys_user u "
            + "left join fa_user_profile p on p.user_id = u.user_id::varchar "
            + "left join sys_oss o on o.oss_id = u.avatar "
            + "where u.user_id = ?::bigint and u.del_flag = '0'",
            rs -> rs.next() ? row(rs) : null,
            userId);
        return m == null ? Map.of() : m;
    }

    private static Map<String, Object> row(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", rs.getString("id"));
        m.put("name", rs.getString("name"));
        m.put("photo", rs.getString("photo"));
        return m;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
