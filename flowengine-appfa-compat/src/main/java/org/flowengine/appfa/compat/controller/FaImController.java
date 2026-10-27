package org.flowengine.appfa.compat.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.service.FaImService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa IM 会话与历史（自 srjeeping LayimDataController 1:1 迁移）。
 * 响应字段名严格对齐旧实现（contact.vue / detail.vue 消费键：toUserId/toUserName/toUserPhoto/
 * unRead/type/message[]/groupname 等，历史消息 fromId+fromid 双键输出）。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaImController {

    private final JdbcTemplate jdbcTemplate;
    private final FaImService imService;

    /** 会话列表：GET /fa/admin/mmLayIMData/findListLayimUser */
    @GetMapping("/admin/mmLayIMData/findListLayimUser")
    public FaResult findListLayimUser(HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        List<Map<String, Object>> sessions = jdbcTemplate.query(
            "select id, to_user_id, to_user_name, to_user_photo, type, group_id, un_read, "
            + "coalesce(toping_time is not null, false) as top, not_disturb, last_chat_time, last_msg_preview "
            + "from layim_users where user_id = ?::varchar order by toping_time desc nulls last, last_chat_time desc nulls last",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                String peerId = rs.getString("to_user_id");
                m.put("id", peerId);
                m.put("toUserId", peerId);
                m.put("toUserName", rs.getString("to_user_name"));
                m.put("toUserPhoto", rs.getString("to_user_photo"));
                String type = rs.getString("type");
                m.put("type", type);
                m.put("groupId", rs.getString("group_id"));
                m.put("unRead", rs.getObject("un_read") == null ? 0 : rs.getObject("un_read"));
                // 强制未读标记（setUnread readStatus=1 写入的轻量表）叠加到角标，旧口径一致
                Integer forced = jdbcTemplate.queryForObject(
                    "select count(*) from im_msg_content_read where user_id = ?::varchar and to_user_id = ? and unread = '1'",
                    Integer.class, uid, peerId);
                if (forced != null && forced > 0 && (Integer) m.get("unRead") == 0) {
                    m.put("unRead", 1);
                }
                m.put("top", rs.getBoolean("top"));
                m.put("notDisturb", rs.getString("not_disturb"));
                m.put("imUserId", peerId);
                // 会话内最近 5 条消息（旧 findListLayimUser 每项带 message 数组，前端取最后一条做摘要）
                List<Map<String, Object>> msgs = recentMessages(uid, peerId, type);
                m.put("message", msgs);
                return m;
            }, uid);
        return FaResult.ok(sessions);
    }

    /** 群聊列表：GET /fa/admin/mmLayIMData/getGroupChatList */
    @GetMapping("/admin/mmLayIMData/getGroupChatList")
    public FaResult getGroupChatList(HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        List<Map<String, Object>> groups = jdbcTemplate.query(
            "select g.group_id, g.group_name, g.group_avatar, "
            + "coalesce(l.toping_time is not null, false) as top "
            + "from im_group_user gu "
            + "join im_group g on g.group_id = gu.group_id and g.del_flag = 0 "
            + "left join layim_users l on l.user_id = gu.user_id::varchar and l.to_user_id = gu.group_id and l.type = 'group' "
            + "where cast(gu.user_id as varchar) = ? and gu.delete_type = '0' "
            + "order by top desc nulls last, g.create_time desc",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getString("group_id"));
                m.put("groupname", rs.getString("group_name"));
                m.put("name", rs.getString("group_name"));
                m.put("avatar", rs.getString("group_avatar"));
                m.put("type", "group");
                m.put("top", rs.getBoolean("top"));
                return m;
            }, uid);
        return FaResult.ok(groups).page(1, groups.size(), groups.size());
    }

    /** 历史消息：GET /fa/admin/mmLayIMData/getUserChatlogLimitNum?id=&type=&pageNo=&pageSize= */
    @GetMapping({"/admin/mmLayIMData/getUserChatlogLimitNum", "/mmLayIMData/getUserChatlogLimitNum",
        "/api/mmLayIMData/getUserChatlogLimitNum"})
    public FaResult getUserChatlogLimitNum(@RequestParam(required = false) String id,
                                           @RequestParam(required = false, defaultValue = "friend") String type,
                                           @RequestParam(required = false) Integer pageNo,
                                           @RequestParam(required = false) Integer pageSize,
                                           HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        if (id == null || id.isBlank()) {
            return FaResult.fail("110000", "会话ID不能为空");
        }
        int pn = FaAuth.pageNo(pageNo);
        int ps = FaAuth.pageSize(pageSize, 20);
        boolean isGroup = "group".equals(type);

        StringBuilder sql = new StringBuilder(
            "select msg_id, from_id, to_user_id, msg_source_id, type, content, content_type, "
            + "extract(epoch from \"timestamp\") * 1000 as ts_millis, read_state, extra_data "
            + "from im_msg_content where is_show = '0' and ");
        List<Object> args = new ArrayList<>();
        if (isGroup) {
            sql.append("type = 'group' and msg_source_id = ?");
            args.add(id);
        } else {
            sql.append("type = 'friend' and ((from_id = ?::varchar and to_user_id = ?::varchar) or (from_id = ?::varchar and to_user_id = ?::varchar))");
            args.add(uid);
            args.add(id);
            args.add(id);
            args.add(uid);
        }
        // 倒序取页再翻正（旧实现：limit num 取最近，前端 prepend）
        sql.append(" order by \"timestamp\" desc limit ? offset ?");
        args.add(ps);
        args.add((long) (pn - 1) * ps);

        List<Map<String, Object>> rows = new ArrayList<>(jdbcTemplate.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            String fromId = rs.getString("from_id");
            Map<String, Object> sender = imService.userInfo(fromId);
            String content = rs.getString("content");
            String contentType = rs.getString("content_type");
            // FILE 消息旧实现把文件名/大小拼进 content 文本；contenturl 存 extra_data
            Map<String, Object> extra = parseExtra(rs.getString("extra_data"));
            m.put("msgId", rs.getString("msg_id"));
            m.put("id", rs.getString("msg_id"));
            m.put("cid", extra.get("cid"));
            m.put("fromId", fromId);
            m.put("fromid", fromId);
            m.put("toUserId", rs.getString("to_user_id"));
            m.put("type", rs.getString("type"));
            m.put("username", sender.get("name"));
            m.put("userName", sender.get("name"));
            m.put("avatar", sender.get("photo"));
            m.put("content", content);
            m.put("contentType", contentType == null ? "TEXT" : contentType);
            long ts = ((Number) rs.getObject("ts_millis")).longValue();
            m.put("timestamp", ts);
            m.put("timesTamp", ts);
            m.put("createTime", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(new java.util.Date(ts)));
            m.put("date", m.get("createTime"));
            m.put("readState", rs.getObject("read_state"));
            m.put("contenturl", extra.get("contenturl"));
            m.put("fileName", extra.get("fileName"));
            m.put("fileSize", extra.get("fileSize"));
            m.put("latitude", extra.get("latitude"));
            m.put("longitude", extra.get("longitude"));
            m.put("address", extra.get("address"));
            return m;
        }, args.toArray()));
        java.util.Collections.reverse(rows);

        Timestamp recently = jdbcTemplate.query(
            "select max(\"timestamp\") from im_msg_content where is_show = '0' and "
            + (isGroup ? "type = 'group' and msg_source_id = ?" : "type = 'friend' and ((from_id = ?::varchar and to_user_id = ?::varchar) or (from_id = ?::varchar and to_user_id = ?::varchar))"),
            rs -> rs.next() ? rs.getTimestamp(1) : null,
            isGroup ? new Object[]{id} : new Object[]{uid, id, id, uid});
        // appfa detail.vue 直接 res.data.map()——data 必须是消息数组本体；
        // dataSize/recentlyDate 平铺响应顶层（旧 LayimDataController 同款 Result.put 口径）
        return FaResult.ok(rows)
            .field("dataSize", rows.size())
            .field("recentlyDate", recently == null ? "" : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(recently));
    }

    /** 删除会话：GET /fa/admin/mmLayIMData/deleteLayimUser?id= */
    @GetMapping("/admin/mmLayIMData/deleteLayimUser")
    public FaResult deleteLayimUser(@RequestParam String id, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        int n = jdbcTemplate.update(
            "delete from layim_users where user_id = ?::varchar and to_user_id = ?", uid, id);
        // 用户口径：后端删 0 行不算成功
        return n > 0 ? FaResult.ok().message("删除成功") : FaResult.fail("110000", "会话不存在");
    }

    /** 会话置顶：GET /fa/admin/mmLayIMData/addTopping?id= */
    @GetMapping("/admin/mmLayIMData/addTopping")
    public FaResult addTopping(@RequestParam String id, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        jdbcTemplate.update(
            "update layim_users set toping_time = now() where user_id = ?::varchar and to_user_id = ?", uid, id);
        return FaResult.ok().message("置顶成功");
    }

    /** 取消置顶：GET /fa/admin/mmLayIMData/deleteTopping?id= */
    @GetMapping("/admin/mmLayIMData/deleteTopping")
    public FaResult deleteTopping(@RequestParam String id, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        jdbcTemplate.update(
            "update layim_users set toping_time = null where user_id = ?::varchar and to_user_id = ?", uid, id);
        return FaResult.ok().message("已取消置顶");
    }

    /** 免打扰：GET /fa/admin/mmLayIMData/setNotDisturb?id=&notDisturb=&type= */
    @GetMapping("/admin/mmLayIMData/setNotDisturb")
    public FaResult setNotDisturb(@RequestParam String id,
                                  @RequestParam(required = false, defaultValue = "0") String notDisturb,
                                  @RequestParam(required = false) String type,
                                  HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        jdbcTemplate.update(
            "update layim_users set not_disturb = ? where user_id = ?::varchar and to_user_id = ?",
            notDisturb, uid, id);
        return FaResult.ok().message("设置成功");
    }

    /** 已读/未读标记：GET /fa/admin/mmLayIMData/setUnread?toUserId=&readStatus=&msgId= */
    @GetMapping("/admin/mmLayIMData/setUnread")
    public FaResult setUnread(@RequestParam(required = false) String toUserId,
                              @RequestParam(required = false, defaultValue = "0") String readStatus,
                              @RequestParam(required = false) String msgId,
                              HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        if (toUserId == null || toUserId.isBlank()) {
            return FaResult.fail("110000", "参数缺失");
        }
        if ("0".equals(readStatus)) {
            // 标已读：该对方发来的未读消息全部置读 + 清会话角标 + 撤强制未读标记
            jdbcTemplate.update(
                "update im_msg_content set read_state = 0 where to_user_id = ?::varchar and from_id = ?::varchar and read_state = 1",
                uid, toUserId);
            jdbcTemplate.update(
                "update layim_users set un_read = 0 where user_id = ?::varchar and to_user_id = ?",
                uid, toUserId);
            jdbcTemplate.update(
                "delete from im_msg_content_read where user_id = ?::varchar and to_user_id = ?", uid, toUserId);
        } else {
            // 强制未读：轻量标记表（旧 im_msg_content_read 语义）
            jdbcTemplate.update(
                "delete from im_msg_content_read where user_id = ?::varchar and to_user_id = ?", uid, toUserId);
            jdbcTemplate.update(
                "insert into im_msg_content_read (id, user_id, to_user_id, unread, create_date) values (?,?,?,?,now())",
                cn.hutool.core.util.IdUtil.fastSimpleUUID(), uid, toUserId, "1");
        }
        return FaResult.ok().message("设置成功");
    }

    /** 全部未读：GET /fa/admin/mmLayIMData/getAllUnread */
    @GetMapping("/admin/mmLayIMData/getAllUnread")
    public FaResult getAllUnread(HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        List<Map<String, Object>> unread = jdbcTemplate.query(
            "select msg_id, from_id, to_user_id, type, msg_source_id, content, content_type, "
            + "extract(epoch from \"timestamp\") * 1000 as ts_millis "
            + "from im_msg_content where to_user_id = ?::varchar and read_state = 1 and is_show = '0' "
            + "order by \"timestamp\" asc limit 200",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("msgId", rs.getString("msg_id"));
                m.put("id", rs.getString("msg_id"));
                m.put("fromId", rs.getString("from_id"));
                m.put("fromid", rs.getString("from_id"));
                m.put("type", rs.getString("type"));
                m.put("content", rs.getString("content"));
                m.put("contentType", rs.getString("content_type"));
                m.put("timestamp", ((Number) rs.getObject("ts_millis")).longValue());
                return m;
            }, uid);
        return FaResult.ok(unread).page(1, unread.size(), unread.size());
    }

    /** 群成员：GET /fa/admin/mmLayIMData/getGroupUserAll?id= —— data={list:[成员]} */
    @GetMapping("/admin/mmLayIMData/getGroupUserAll")
    public FaResult getGroupUserAll(@RequestParam String id, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        List<Map<String, Object>> members = jdbcTemplate.query(
            "select cast(gu.user_id as varchar) as user_id, gu.user_name, gu.user_avatar, gu.position "
            + "from im_group_user gu where gu.group_id = ? and gu.delete_type = '0' order by gu.position desc, gu.create_date",
            (rs, i) -> {
                String memberId = rs.getString("user_id");
                Map<String, Object> info = imService.userInfo(memberId);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", memberId);
                m.put("username", info.getOrDefault("name", rs.getString("user_name")));
                m.put("name", info.getOrDefault("name", rs.getString("user_name")));
                m.put("photo", info.get("photo") != null ? info.get("photo") : rs.getString("user_avatar"));
                m.put("avatar", info.get("photo") != null ? info.get("photo") : rs.getString("user_avatar"));
                m.put("position", rs.getString("position"));
                return m;
            }, id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", members);
        data.put("appListJson", "[]");
        data.put("apps", "");
        data.put("start", "");
        // appfa 两个真实调用方（contact.vue 群头像、group-info.vue 成员数）都把 res.data 直接当数组
        // （memberRes.data || [] 后取 .length/.members）——旧 {list:[...]} 包法会让 memberCount 恒 NaN；
        // 1:1 旧形与可用形冲突时按前端消费为准，改回数组直出
        return FaResult.ok(members).field("groupData", data);
    }

    /** 群信息：GET /fa/admin/mmLayIMData/getGroupInfo?groupId=（旧无HTTP端点，按内部服务口径补齐） */
    @GetMapping("/admin/mmLayIMData/getGroupInfo")
    public FaResult getGroupInfo(@RequestParam(required = false) String groupId,
                                 @RequestParam(required = false) String id,
                                 HttpServletRequest request) {
        String gid = groupId != null ? groupId : id;
        if (gid == null || gid.isBlank()) {
            return FaResult.fail("110000", "群ID不能为空");
        }
        Map<String, Object> group = jdbcTemplate.query(
            "select group_id, group_name, group_avatar, create_time from im_group where group_id = ? and del_flag = 0",
            rs -> rs.next() ? map4(
                "id", rs.getString("group_id"),
                "groupname", rs.getString("group_name"),
                "avatar", rs.getString("group_avatar"),
                "createTime", rs.getTimestamp("create_time") != null ? rs.getTimestamp("create_time").toString() : null) : null, gid);
        if (group == null) {
            return FaResult.fail("110000", "群不存在");
        }
        Long count = jdbcTemplate.queryForObject(
            "select count(*) from im_group_user where group_id = ? and delete_type = '0'", Long.class, gid);
        group.put("memberCount", count == null ? 0 : count);
        group.put("announcement", null);
        return FaResult.ok(group);
    }

    /** 历史消息落库通道（旧 /api/layim/message/save）：POST body {fromId,toUserId,type,content,contentType,cid} */
    @PostMapping("/api/layim/message/save")
    public FaResult saveMessage(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        String fromId = body.get("fromId") != null ? String.valueOf(body.get("fromId")) : uid;
        String toUserId = str(body.get("toUserId"));
        String type = body.get("type") == null ? "friend" : String.valueOf(body.get("type"));
        String content = str(body.get("content"));
        String contentType = body.get("contentType") == null ? "TEXT" : String.valueOf(body.get("contentType"));
        if (fromId == null || toUserId == null || content == null) {
            return FaResult.fail("110000", "消息参数不完整");
        }
        String msgId = imService.saveMessage(fromId, toUserId, type, content, contentType,
            str(body.get("cid")), Map.of());
        return FaResult.ok(Map.of("msgId", msgId));
    }

    // ==================== 私有工具 ====================

    /** 会话最近 5 条消息（列表摘要），字段对齐 detail.vue 消费 */
    private List<Map<String, Object>> recentMessages(String uid, String peerId, String type) {
        boolean isGroup = "group".equals(type);
        StringBuilder sql = new StringBuilder(
            "select msg_id, from_id, content, content_type, extract(epoch from \"timestamp\") * 1000 as ts_millis "
            + "from im_msg_content where is_show = '0' and ");
        List<Object> args = new ArrayList<>();
        if (isGroup) {
            sql.append("type = 'group' and msg_source_id = ?");
            args.add(peerId);
        } else {
            sql.append("type = 'friend' and ((from_id = ?::varchar and to_user_id = ?::varchar) or (from_id = ?::varchar and to_user_id = ?::varchar))");
            args.add(uid);
            args.add(peerId);
            args.add(peerId);
            args.add(uid);
        }
        sql.append(" order by \"timestamp\" desc limit 5");
        List<Map<String, Object>> msgs = new ArrayList<>(jdbcTemplate.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("msgId", rs.getString("msg_id"));
            m.put("fromId", rs.getString("from_id"));
            m.put("fromid", rs.getString("from_id"));
            m.put("content", rs.getString("content"));
            m.put("contentType", rs.getString("content_type"));
            m.put("timestamp", ((Number) rs.getObject("ts_millis")).longValue());
            m.put("date", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(new java.util.Date(((Number) rs.getObject("ts_millis")).longValue())));
            return m;
        }, args.toArray()));
        java.util.Collections.reverse(msgs);
        return msgs;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseExtra(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    /** 4 对键值构造可含 null 的有序 Map（Map.of 对 null 值直接 NPE） */
    private static Map<String, Object> map4(String k1, Object v1, String k2, Object v2,
                                            String k3, Object v3, String k4, Object v4) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(k1, v1);
        m.put(k2, v2);
        m.put(k3, v3);
        m.put(k4, v4);
        return m;
    }

    private static String nullSafe(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
