package org.flowengine.appfa.compat.controller;

import cn.hutool.core.util.IdUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.service.FaImService;
import org.flowengine.application.im.dto.MessageWithdrawDTO;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImMessageWithdrawService;
import org.flowengine.application.im.service.ImReadRecordService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261027-chenweihua-appfa IM 会话与历史。
 * <p>
 * 对外报文与旧后台 srjeeping 完全一致（contact.vue / detail.vue 消费键：toUserId/toUserName/
 * toUserPhoto/unRead/type/message[]/groupname，历史 fromId+fromid 双键），
 * 但数据源已统一为 PC 原生 IM 表：im_session / im_message / im_group / im_group_member。
 * 因此移动端与 PC 端看到的是同一份历史、同一份未读、同一份群成员，无需任何跨端同步。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaImController {

    private final JdbcTemplate jdbcTemplate;
    private final FaImService imService;
    /**
     * 20261027-chenweihua：消息撤回复用原生服务。
     * 权限（仅发送者）、时限（默认 2 分钟）、分布式锁、withdraw_time 落库、
     * PC + 移动端双通道推送全部与 PC 端同一套实现，避免两端规则漂移。
     */
    private final ImMessageWithdrawService withdrawService;
    /**
     * 20261027-chenweihua：已读复用原生服务（同撤回复用思路）。
     * setUnread 标已读委托原生 markAsRead：消息置读 → 读游标 → Redis 未读清零 →
     * 历史缓存失效 → 回执落库（im_message_read_receipt）→ PC/App 双通道推送，
     * 一套实现两端语义一致，不再各自维护一份「只清角标不写回执」的残缺逻辑。
     */
    private final ImMessageApplicationService imMessageService;
    /** 20261027-chenweihua：已读记录查询（App「已读详情/未读详情」弹框数据源） */
    private final ImReadRecordService readRecordService;

    /** 会话列表：GET /fa/admin/mmLayIMData/findListLayimUser（数据源：im_session） */
    @GetMapping("/admin/mmLayIMData/findListLayimUser")
    public FaResult findListLayimUser(HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        // 会话行只存 id/未读/置顶；昵称头像按目标实时 join（私聊取用户，群聊取群），
        // 避免原生建会话时写死的「用户123/群聊123」占位名出现在移动端列表上
        List<Map<String, Object>> sessions = jdbcTemplate.query(
            "select s.session_type, s.target_user_id, s.group_id, s.unread_count, s.is_top, s.is_muted, "
            + "case when s.session_type = 'group' then g.group_name else u.nick_name end as peer_name, "
            + "case when s.session_type = 'group' then g.group_avatar else coalesce(p.photo, o.url) end as peer_photo "
            + "from im_session s "
            + "left join im_group g on g.group_id = s.group_id and g.del_flag = 0 "
            + "left join sys_user u on cast(u.user_id as varchar) = s.target_user_id "
            + "left join fa_user_profile p on p.user_id = s.target_user_id "
            + "left join sys_oss o on o.oss_id = u.avatar "
            + "where s.owner_id = ?::varchar and s.del_flag = '0' "
            + "order by s.is_top desc, s.last_message_time desc nulls last",
            (rs, i) -> {
                boolean isGroup = "group".equals(rs.getString("session_type"));
                String peerId = isGroup ? rs.getString("group_id") : rs.getString("target_user_id");
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", peerId);
                m.put("toUserId", peerId);
                m.put("toUserName", rs.getString("peer_name"));
                m.put("toUserPhoto", rs.getString("peer_photo"));
                m.put("type", isGroup ? "group" : "friend");
                m.put("groupId", isGroup ? peerId : "");
                m.put("unRead", rs.getObject("unread_count") == null ? 0 : rs.getObject("unread_count"));
                m.put("top", "1".equals(rs.getString("is_top")));
                m.put("notDisturb", rs.getString("is_muted"));
                m.put("imUserId", peerId);
                // 会话最近 5 条（旧报文每项带 message 数组，前端取最后一条做摘要）
                m.put("message", recentMessages(isGroup ? peerId : FaImService.buildSessionId(uid, peerId)));
                return m;
            }, uid);
        return FaResult.ok(sessions);
    }

    /** 群聊列表：GET /fa/admin/mmLayIMData/getGroupChatList（im_group_member ∪ im_group_user） */
    @GetMapping("/admin/mmLayIMData/getGroupChatList")
    public FaResult getGroupChatList(HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        // 并集：新群成员在 im_group_member；历史 appfa 群成员只在 im_group_user，两者都算我的群
        // memberCount：appfa select.vue 直接读该字段展示，旧口径无此列，用两表成员数并集补齐
        List<Map<String, Object>> groups = jdbcTemplate.query(
            "select g.group_id, g.group_name, g.group_avatar, "
            + "coalesce(s.is_top = '1', false) as top, "
            + "(select count(distinct mm.uid) from ("
            + "   select cast(m.user_id as varchar) as uid from im_group_member m where m.group_id = g.group_id and m.del_flag = '0' "
            + "   union select cast(gu.user_id as varchar) from im_group_user gu where gu.group_id = g.group_id and gu.delete_type = '0'"
            + ") mm) as member_count "
            + "from im_group g "
            + "join ("
            + "  select group_id from im_group_member where user_id = ?::bigint and del_flag = '0' "
            + "  union "
            + "  select group_id from im_group_user where cast(user_id as varchar) = ? and delete_type = '0'"
            + ") mine on mine.group_id = g.group_id "
            + "left join im_session s on s.group_id = g.group_id and s.session_type = 'group' "
            + "  and s.owner_id = ?::varchar and s.del_flag = '0' "
            + "where g.del_flag = 0 "
            + "order by top desc, g.create_time desc",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getString("group_id"));
                m.put("groupname", rs.getString("group_name"));
                m.put("name", rs.getString("group_name"));
                m.put("avatar", rs.getString("group_avatar"));
                m.put("type", "group");
                m.put("top", rs.getBoolean("top"));
                m.put("memberCount", rs.getObject("member_count"));
                return m;
            }, uid, uid, uid);
        return FaResult.ok(groups).page(1, groups.size(), groups.size());
    }

    /**
     * 历史消息：GET /fa/admin/mmLayIMData/getUserChatlogLimitNum?id=&type=&pageNo=&pageSize=（数据源：im_message）
     * <p>
     * 20261028-安全整改（BUG-009，审计 P1）：群聊历史增加群成员校验。
     * 原实现群聊 sessionId 直接取客户端 groupId 且无成员校验，任何登录用户可读任意群历史；
     * 现要求当前用户是该群成员（im_group_member ∪ im_group_user，与 getGroupChatList 同口径），否则拒绝。
     */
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
        if (isGroup && !isGroupMember(uid, id)) {
            return FaResult.fail("110000", "非群成员，无权查看群消息");
        }
        String sessionId = isGroup ? id : FaImService.buildSessionId(uid, id);

        // 倒序取页再翻正（旧实现：limit num 取最近，前端 prepend）
        // withdraw_time 必须取：撤回只打标不清空 content，不取就会把已撤回消息的原文显示出来。
        // 注意 im_message 无 status 列，撤回的唯一判据就是 withdraw_time（见 ImMessagePO / V20261020_36）。
        List<Map<String, Object>> rows = new ArrayList<>(jdbcTemplate.query(
            "select id, from_user_id, to_user_id, chat_type, content, content_type, is_read, client_msg_id, "
            + "extract(epoch from send_time) * 1000 as ts_millis, ext_data, withdraw_time "
            + "from im_message where session_id = ? and del_flag = '0' "
            + "order by send_time desc, conversation_seq desc nulls last limit ? offset ?",
            (rs, i) -> toHistoryVO(rs.getString("id"), rs.getString("from_user_id"),
                rs.getString("to_user_id"), rs.getString("chat_type"), rs.getString("content"),
                rs.getString("content_type"), rs.getString("is_read"), rs.getString("client_msg_id"),
                rs.getObject("ts_millis"), rs.getString("ext_data"),
                rs.getTimestamp("withdraw_time")),
            sessionId, ps, (long) (pn - 1) * ps));
        java.util.Collections.reverse(rows);

        java.sql.Timestamp recently = jdbcTemplate.query(
            "select max(send_time) from im_message where session_id = ? and del_flag = '0'",
            rs -> rs.next() ? rs.getTimestamp(1) : null, sessionId);
        // appfa detail.vue 直接 res.data.map()——data 必须是消息数组本体
        return FaResult.ok(rows)
            .field("dataSize", rows.size())
            .field("recentlyDate", recently == null ? "" : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(recently));
    }

    /** 删除会话：GET /fa/admin/mmLayIMData/deleteLayimUser?id=（软删 im_session 行） */
    @GetMapping("/admin/mmLayIMData/deleteLayimUser")
    public FaResult deleteLayimUser(@RequestParam String id, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        int n = jdbcTemplate.update(
            "update im_session set del_flag = '1', update_time = now() "
            + "where owner_id = ?::varchar and del_flag = '0' and (target_user_id = ? or group_id = ?)",
            uid, id, id);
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
            "update im_session set is_top = '1', update_time = now() "
            + "where owner_id = ?::varchar and (target_user_id = ? or group_id = ?)", uid, id, id);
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
            "update im_session set is_top = '0', update_time = now() "
            + "where owner_id = ?::varchar and (target_user_id = ? or group_id = ?)", uid, id, id);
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
            "update im_session set is_muted = ?, update_time = now() "
            + "where owner_id = ?::varchar and (target_user_id = ? or group_id = ?)",
            "1".equals(notDisturb) ? "1" : "0", uid, id, id);
        return FaResult.ok().message("设置成功");
    }

    /** 已读/未读标记：GET /fa/admin/mmLayIMData/setUnread?toUserId=&readStatus=&msgId=&chatType= */
    @GetMapping("/admin/mmLayIMData/setUnread")
    public FaResult setUnread(@RequestParam(required = false) String toUserId,
                              @RequestParam(required = false, defaultValue = "0") String readStatus,
                              @RequestParam(required = false) String msgId,
                              @RequestParam(required = false) String chatType,
                              HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        if (toUserId == null || toUserId.isBlank()) {
            return FaResult.fail("110000", "参数缺失");
        }
        // 判断该对端是群还是人：优先用入参 chatType（App 本就持有会话类型，省一次 DB 查询）；
        // 缺省按旧报文回查 im_session：群会话 group_id=toUserId，私聊 target_user_id=toUserId
        boolean isGroup;
        if (chatType != null && !chatType.isBlank()) {
            isGroup = "group".equals(chatType);
        } else {
            String sessionType = jdbcTemplate.query(
                "select session_type from im_session where owner_id = ?::varchar and del_flag = '0' "
                + "and (target_user_id = ? or group_id = ?) order by update_time desc nulls last limit 1",
                rs -> rs.next() ? rs.getString(1) : null, uid, toUserId, toUserId);
            isGroup = "group".equals(sessionType);
        }

        if ("0".equals(readStatus)) {
            // 20261027-chenweihua：标已读委托原生 markAsRead（与 PC 同一实现）——
            // 消息置读 → 读游标 → Redis 未读清零 → 历史缓存失效 → 回执落 im_message_read_receipt
            // → 单点推送 msg_state 给发送方（PC SSE + App SSE 双通道），对方端上即时显示「已读」。
            // 原「只清角标、不写回执、不推事件」的旧 SQL 分支废弃。
            imMessageService.markAsRead(uid, toUserId, isGroup ? "group" : "friend");
            // 角标必须继续落表：App 会话列表（findListLayimUser）读的是 im_session/im_group_member 的
            // unread_count 列，原生 markAsRead 只清 Redis 缓存不写这两列，缺了会角标残留
            if (isGroup) {
                jdbcTemplate.update(
                    "update im_group_member set unread_count = 0 "
                    + "where group_id = ? and user_id = ?::bigint and del_flag = '0'", toUserId, uid);
            }
            jdbcTemplate.update(
                "update im_session set unread_count = 0, update_time = now() "
                + "where owner_id = ?::varchar and (target_user_id = ? or group_id = ?)",
                uid, toUserId, toUserId);
        } else {
            // 强制未读：会话未读置 1；没有会话行时补建（旧实现写轻量标记表，这里等价保证角标=1）
            int n = jdbcTemplate.update(
                "update im_session set unread_count = 1, update_time = now() "
                + "where owner_id = ?::varchar and (target_user_id = ? or group_id = ?)",
                uid, toUserId, toUserId);
            if (n == 0) {
                jdbcTemplate.update(
                    "insert into im_session (id, session_type, owner_id, target_user_id, group_id, "
                    + "unread_count, is_top, is_muted, status, del_flag, create_by, create_time, update_time) "
                    + "values (?,?,?,?,?, 1, '0', '0', '0', '0', ?, now(), now())",
                    IdUtil.fastSimpleUUID(), isGroup ? "group" : "single", uid,
                    isGroup ? null : toUserId, isGroup ? toUserId : null, uid);
            }
        }
        return FaResult.ok().message("设置成功");
    }

    /** 全部未读：GET /fa/admin/mmLayIMData/getAllUnread（与旧实现一致，仅统计私聊未读） */
    @GetMapping("/admin/mmLayIMData/getAllUnread")
    public FaResult getAllUnread(HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        List<Map<String, Object>> unread = jdbcTemplate.query(
            "select id, from_user_id, to_user_id, chat_type, content, content_type, "
            + "extract(epoch from send_time) * 1000 as ts_millis "
            + "from im_message where to_user_id = ?::bigint and is_read = '0' and del_flag = '0' "
            + "order by send_time asc limit 200",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                String msgId = rs.getString("id");
                m.put("msgId", msgId);
                m.put("id", msgId);
                m.put("fromId", rs.getString("from_user_id"));
                m.put("fromid", rs.getString("from_user_id"));
                m.put("type", "group".equals(rs.getString("chat_type")) ? "group" : "friend");
                m.put("content", rs.getString("content"));
                m.put("contentType", FaImService.contentTypeText(rs.getString("content_type")));
                m.put("timestamp", FaImService.parseTs(rs.getObject("ts_millis")));
                return m;
            }, uid);
        return FaResult.ok(unread).page(1, unread.size(), unread.size());
    }

    /**
     * 群成员：GET /fa/admin/mmLayIMData/getGroupUserAll?id=（原生优先，旧表兜底）
     * 参数兼容：appfa 两个页面传的参数名不同——contact.vue 传 id、group-info.vue 传 groupId，
     * 两者都接受，避免前端因参数名缺失直接 400。
     */
    @GetMapping("/admin/mmLayIMData/getGroupUserAll")
    public FaResult getGroupUserAll(@RequestParam(required = false) String id,
                                    @RequestParam(required = false) String groupId,
                                    HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        String gid = id != null && !id.isBlank() ? id : groupId;
        if (gid == null || gid.isBlank()) {
            return FaResult.fail("110000", "群ID不能为空");
        }
        List<Map<String, Object>> members = groupMembers(gid);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("list", members);
        data.put("appListJson", "[]");
        data.put("apps", "");
        data.put("start", "");
        // appfa 两个调用方都把 res.data 直接当数组，故数组直出（旧形 {list:[]} 会让成员数恒 NaN）
        return FaResult.ok(members).field("groupData", data);
    }

    /** 群信息：GET /fa/admin/mmLayIMData/getGroupInfo?groupId= */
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
            "select count(*) from im_group_member where group_id = ? and del_flag = '0'", Long.class, gid);
        if (count == null || count == 0) {
            // 旧表兜底：历史 appfa 群成员
            count = jdbcTemplate.queryForObject(
                "select count(*) from im_group_user where group_id = ? and delete_type = '0'", Long.class, gid);
        }
        group.put("memberCount", count == null ? 0 : count);
        // announcement 是后端口径；appfa group-info.vue 用的是 notice，两个都给，避免前端缺字段
        group.put("announcement", null);
        group.put("notice", null);
        // 群名别名：group-info.vue 读 name，contact.vue 读 groupname
        group.put("name", group.get("groupname"));
        return FaResult.ok(group);
    }

    /**
     * 历史消息落库通道（旧 /api/layim/message/save）：POST body {fromId,toUserId,type,content,contentType,cid}
     * 统一写入原生 im_message，与实时发送同一条路径。
     * <p>
     * 20261028-安全整改（BUG-007 同类，审计 P0）：发送者身份强制取登录态，忽略请求体 fromId，
     * 与实时发送通道同一口径，堵匿名/低权冒名落库。
     */
    @PostMapping("/api/layim/message/save")
    public FaResult saveMessage(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        String fromId = uid;
        String toUserId = str(body.get("toUserId"));
        String type = body.get("type") == null ? "friend" : String.valueOf(body.get("type"));
        String content = str(body.get("content"));
        String contentType = body.get("contentType") == null ? "TEXT" : String.valueOf(body.get("contentType"));
        if (toUserId == null || content == null) {
            return FaResult.fail("110000", "消息参数不完整");
        }
        String msgId = imService.saveMessage(fromId, toUserId, type, content, contentType,
            str(body.get("cid")), Map.of());
        return FaResult.ok(Map.of("msgId", msgId));
    }

    /**
     * 20261027-chenweihua：撤回消息：POST /fa/admin/mmLayIMData/withdrawMessage（body: msgId / reason）
     * <p>
     * 落库只打 withdraw_time 标（im_message 无 status 列），历史与轮询接口据此把消息渲染成撤回态；
     * 实时侧由原生撤回服务经 ImAppfaPushPort 推 withdraw 事件，本端与对端都就地更新，不需重新拉历史。
     */
    @PostMapping("/admin/mmLayIMData/withdrawMessage")
    public FaResult withdrawMessage(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        String msgId = str(body.get("msgId"));
        if (msgId == null || msgId.isBlank()) {
            return FaResult.fail("110000", "消息ID不能为空");
        }
        Long userId;
        try {
            userId = Long.valueOf(uid.trim());
        } catch (NumberFormatException e) {
            log.warn("[FaIm] 撤回用户ID非法: uid={}", uid);
            return FaResult.notLogin("用户未登录");
        }
        boolean success = withdrawService.withdrawMessage(
            new MessageWithdrawDTO(msgId.trim(), userId, str(body.get("reason")), null));
        if (success) {
            return FaResult.ok().message("撤回成功");
        }
        // 原生服务只返回布尔，失败时按判据反查一次给出与 PC 一致的提示
        if (withdrawService.isWithdrawn(msgId)) {
            return FaResult.fail("110000", "消息已撤回");
        }
        if (!withdrawService.isWithinWithdrawWindow(msgId)) {
            return FaResult.fail("110000", "超过可撤回时间");
        }
        return FaResult.fail("110000", "只能撤回自己的消息");
    }

    /**
     * 20261027-chenweihua：批量已读计数：GET /fa/admin/mmLayIMData/getMsgReadStatus?ids=a,b,c
     * <p>
     * App 聊天气泡的「已读x/未读y」真实计数来源（替代旧版写死的 19 人假设）。
     * 只统计「自己发出」的消息（已读态对发送者才有意义），与原生 getMsgReadInfo 同口径、
     * 同 200 条上限；数据全部来自 im_message_read_receipt（setUnread 委托原生 markAsRead 后落库）。
     * <p>
     * 计数规则：
     * 1. 私聊：对方读过即全读 → unread = readCount > 0 ? 0 : 1（总数恒为 1）；
     * 2. 群聊：App 端没有群成员名册，未读数必须由后端算好 →
     *    unread = max(0, 群成员总数 − 已读人数 − 1)，减 1 是排除发送者本人。
     * 已读人数按读者去重（回执本身幂等），并防御性剔除发送者自己。
     * <p>
     * 返回 data = [{msgId, readCount, unreadCount}]，无回执/非本人消息不在结果里。
     */
    @GetMapping("/admin/mmLayIMData/getMsgReadStatus")
    public FaResult getMsgReadStatus(@RequestParam(required = false) String ids, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        if (ids == null || ids.isBlank()) {
            return FaResult.ok(List.of());
        }
        // 拆分 + 去重 + 限量（与原生 MAX_READ_INFO_BATCH 同上限，防止超大 IN 拖垮库）
        List<String> msgIds = new ArrayList<>();
        for (String raw : ids.split(",")) {
            String id = raw.trim();
            if (id.isEmpty() || msgIds.contains(id)) {
                continue;
            }
            msgIds.add(id);
            if (msgIds.size() >= 200) {
                break;
            }
        }
        if (msgIds.isEmpty()) {
            return FaResult.ok(List.of());
        }
        // 只回自己发出的消息（from_user_id 入条件，越权查看他人消息回执在此直接隔绝）
        String placeholders = String.join(",", java.util.Collections.nCopies(msgIds.size(), "?"));
        List<Object> args = new ArrayList<>(msgIds.size() + 1);
        args.add(uid);
        args.addAll(msgIds);
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select id, chat_type, to_user_id from im_message "
            + "where from_user_id = ?::bigint and del_flag = '0' and id in (" + placeholders + ")",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("msgId", rs.getString("id"));
                m.put("chatType", "group".equals(rs.getString("chat_type")) ? "group" : "friend");
                m.put("toUserId", rs.getString("to_user_id"));
                return m;
            }, args.toArray());
        if (rows.isEmpty()) {
            return FaResult.ok(List.of());
        }

        // 一次批量取全部回执（MGET/单条 SQL），逐条查会把本接口打成 N+1
        List<String> foundIds = rows.stream().map(r -> (String) r.get("msgId")).toList();
        Map<String, List<Map<String, Object>>> readersByMsg = readRecordService.listReadersBatch(foundIds);
        // 群成员总数按 groupId 缓存：同群多条消息只查一次名册
        Map<String, Integer> groupTotalCache = new LinkedHashMap<>();
        List<Map<String, Object>> result = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            String msgId = (String) row.get("msgId");
            List<Map<String, Object>> readers =
                readersByMsg.getOrDefault(msgId, List.of());
            int readCount = 0;
            for (Map<String, Object> r : readers) {
                String readerId = str(r.get("userId"));
                if (readerId != null && !readerId.equals(uid)) {
                    readCount++;
                }
            }
            int unread;
            if ("group".equals(row.get("chatType"))) {
                String groupId = str(row.get("toUserId"));
                int total = groupTotalCache.computeIfAbsent(groupId == null ? "" : groupId,
                    k -> k.isEmpty() ? 0 : imService.groupMemberIds(k).size());
                unread = Math.max(0, total - readCount - 1);
            } else {
                unread = readCount > 0 ? 0 : 1;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("msgId", msgId);
            item.put("readCount", readCount);
            item.put("unreadCount", unread);
            result.add(item);
        }
        return FaResult.ok(result);
    }

    /**
     * 20261027-chenweihua：单条消息已读/未读明细：GET /fa/admin/mmLayIMData/getMsgReadDetail?msgId=
     * <p>
     * App 点击自己发出的气泡弹出的「已读/未读」名单数据源（替代旧版写死的假人名）。
     * 仅消息发送者可查（from_user_id 条件即权限校验）；返回：
     * data = {readList:[{id,name,avatar,readTime(yyyy-MM-dd HH:mm)}], unreadList:[{id,name,avatar}]}
     * <p>
     * 名单口径：
     * 1. readList 来自 im_message_read_receipt（按阅读时间升序），人名/头像缺失时按用户表兜底；
     * 2. 群聊 unreadList = 群名册 − 已读名单 − 发送者本人；
     * 3. 私聊对方只有 1 人：未读则 unreadList=[对方]，已读则置空。
     */
    @GetMapping("/admin/mmLayIMData/getMsgReadDetail")
    public FaResult getMsgReadDetail(@RequestParam(required = false) String msgId,
                                     HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        if (msgId == null || msgId.isBlank()) {
            return FaResult.fail("110000", "消息ID不能为空");
        }
        // from_user_id 条件同时承担权限：看不了别人消息的回执明细
        List<Map<String, Object>> rows = jdbcTemplate.query(
            "select chat_type, to_user_id from im_message "
            + "where id = ? and from_user_id = ?::bigint and del_flag = '0'",
            (rs, i) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("chatType", "group".equals(rs.getString("chat_type")) ? "group" : "friend");
                m.put("toUserId", rs.getString("to_user_id"));
                return m;
            }, msgId.trim(), uid);
        if (rows.isEmpty()) {
            return FaResult.fail("110000", "消息不存在或只能查看自己发送的消息");
        }
        boolean isGroup = "group".equals(rows.get(0).get("chatType"));
        String peerId = str(rows.get(0).get("toUserId"));

        // 已读名单：剔除发送者自己（防御异常回执数据），id 用读者 userId（弹框 key/头像兜底都靠它）
        SimpleDateFormat timeFmt = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        List<Map<String, Object>> readList = new ArrayList<>();
        Set<String> readerIds = new HashSet<>();
        for (Map<String, Object> r : readRecordService.listReaders(msgId.trim())) {
            String readerId = str(r.get("userId"));
            if (readerId == null || readerId.equals(uid)) {
                continue;
            }
            readerIds.add(readerId);
            Map<String, Object> item = memberVO(readerId, str(r.get("userName")), str(r.get("userAvatar")));
            Object ts = r.get("readTime");
            long millis = ts instanceof Number n ? n.longValue() : 0L;
            item.put("readTime", millis > 0 ? timeFmt.format(new Date(millis)) : "");
            readList.add(item);
        }

        List<Map<String, Object>> unreadList = new ArrayList<>();
        if (isGroup && peerId != null) {
            // 群聊：名册 − 已读 − 自己（App 无成员名册，未读名单必须由后端给全量）
            for (Map<String, Object> member : groupMembers(peerId)) {
                String memberId = str(member.get("id"));
                if (memberId == null || memberId.equals(uid) || readerIds.contains(memberId)) {
                    continue;
                }
                unreadList.add(member);
            }
        } else if (!isGroup && readList.isEmpty() && peerId != null) {
            // 私聊：对方仅 1 人，未读名单就是他自己
            unreadList.add(memberVO(peerId, null, null));
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("readList", readList);
        data.put("unreadList", unreadList);
        return FaResult.ok(data);
    }

    // ==================== 私有工具 ====================

    /**
     * 20261027-chenweihua：群成员名册（getGroupUserAll 与已读明细共用）。
     * 原生表优先：im_group_member（新群/PC 建的群）；空则旧表兜底：im_group_user（历史 appfa 群）。
     */
    private List<Map<String, Object>> groupMembers(String groupId) {
        List<Map<String, Object>> members = new ArrayList<>(jdbcTemplate.query(
            "select cast(m.user_id as varchar) as user_id, m.user_name, m.avatar "
            + "from im_group_member m where m.group_id = ? and m.del_flag = '0' "
            + "order by m.join_time nulls last, m.create_time",
            (rs, i) -> memberVO(rs.getString("user_id"), rs.getString("user_name"), rs.getString("avatar")),
            groupId));
        if (members.isEmpty()) {
            members = new ArrayList<>(jdbcTemplate.query(
                "select cast(gu.user_id as varchar) as user_id, gu.user_name, gu.user_avatar as avatar "
                + "from im_group_user gu where gu.group_id = ? and gu.delete_type = '0' "
                + "order by gu.position desc, gu.create_date",
                (rs, i) -> memberVO(rs.getString("user_id"), rs.getString("user_name"), rs.getString("avatar")),
                groupId));
        }
        return members;
    }

    /**
     * 20261028-安全整改（BUG-009）：当前用户是否为群成员。
     * 判定口径与 getGroupChatList 完全一致：im_group_member（新群/PC 群）∪ im_group_user（历史 appfa 群）。
     */
    private boolean isGroupMember(String uid, String groupId) {
        Long n = jdbcTemplate.queryForObject(
            "select count(*) from im_group_member where group_id = ? and user_id = ?::bigint and del_flag = '0'",
            Long.class, groupId, uid);
        if (n != null && n > 0) {
            return true;
        }
        n = jdbcTemplate.queryForObject(
            "select count(*) from im_group_user where group_id = ? and cast(user_id as varchar) = ? and delete_type = '0'",
            Long.class, groupId, uid);
        return n != null && n > 0;
    }

    /** 最近 5 条（会话摘要），字段对齐 contact.vue 摘要与 detail.vue 消费；已撤回的不外露原文 */
    private List<Map<String, Object>> recentMessages(String sessionId) {
        List<Map<String, Object>> msgs = new ArrayList<>(jdbcTemplate.query(
            "select id, from_user_id, content, content_type, "
            + "extract(epoch from send_time) * 1000 as ts_millis, client_msg_id, withdraw_time "
            + "from im_message where session_id = ? and del_flag = '0' "
            + "order by send_time desc, conversation_seq desc nulls last limit 5",
            (rs, i) -> {
                long ts = FaImService.parseTs(rs.getObject("ts_millis"));
                boolean withdrawn = rs.getTimestamp("withdraw_time") != null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("msgId", rs.getString("id"));
                m.put("id", rs.getString("id"));
                m.put("fromId", rs.getString("from_user_id"));
                m.put("fromid", rs.getString("from_user_id"));
                m.put("cid", rs.getString("client_msg_id"));
                m.put("content", withdrawn ? "[撤回消息]" : rs.getString("content"));
                m.put("contentType", withdrawn ? "withdraw"
                    : FaImService.contentTypeText(rs.getString("content_type")));
                m.put("timestamp", ts);
                m.put("date", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(ts)));
                return m;
            }, sessionId));
        java.util.Collections.reverse(msgs);
        return msgs;
    }

    /** 原生消息行 → appfa 历史报文（字段名/读态语义与旧 im_msg_content 口径一致）
     *  <p>媒体、时长、引用一律走 {@link FaImService} 的多键兜底：PC 写 fileUrl/duration/replyInfo，
     *  App 写 contenturl/voiceDuration/videoDuration，两端互看时不能因键名不同而丢字段。 */
    private Map<String, Object> toHistoryVO(String msgId, String fromId, String toUserId, String chatType,
                                            String content, String contentTypeCode, String isRead,
                                            String clientMsgId, Object tsMillis, String extDataJson,
                                            java.sql.Timestamp withdrawTime) {
        long ts = FaImService.parseTs(tsMillis);
        String createTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(ts));
        Map<String, Object> sender = imService.userInfo(fromId);
        Map<String, Object> ext = imService.readExtData(extDataJson);
        boolean withdrawn = withdrawTime != null;
        String contentType = withdrawn ? "withdraw" : FaImService.contentTypeText(contentTypeCode);
        String mediaUrl = withdrawn ? null : FaImService.extMediaUrl(ext, content);
        Integer duration = withdrawn ? null : FaImService.extDuration(ext);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("msgId", msgId);
        m.put("id", msgId);
        m.put("cid", clientMsgId != null ? clientMsgId : ext.get("cid"));
        m.put("fromId", fromId);
        m.put("fromid", fromId);
        m.put("toUserId", toUserId);
        m.put("type", "group".equals(chatType) ? "group" : "friend");
        m.put("username", sender.get("name"));
        m.put("userName", sender.get("name"));
        m.put("avatar", sender.get("photo"));
        // 撤回后正文不外露（appfa MessageItem 按 contentType=withdraw 渲染占位文案）
        m.put("content", withdrawn ? "[撤回消息]" : content);
        m.put("contentType", contentType);
        m.put("timestamp", ts);
        m.put("timesTamp", ts);
        m.put("createTime", createTime);
        m.put("date", createTime);
        // 20261027-chenweihua：readState 统一原生口径（is_read 与 readState 同向：1=已读、0=未读），
        // 与 PC 历史接口、实时推送体三处一致；App 端「已读/未读」展示直接消费此值
        m.put("readState", "1".equals(isRead) ? 1 : 0);
        m.put("isWithdrawn", withdrawn ? "1" : "0");
        m.put("contenturl", mediaUrl);
        m.put("fileUrl", mediaUrl);
        m.put("fileName", ext.get("fileName"));
        m.put("fileSize", ext.get("fileSize"));
        // 时长三个键同出：appfa 语音读 voiceDuration、视频读 videoDuration，PC 用 duration
        m.put("duration", duration);
        m.put("voiceDuration", duration);
        m.put("videoDuration", duration);
        m.put("videoPoster", withdrawn ? null : ext.get("videoPoster"));
        m.put("quotedMessage", withdrawn ? null : FaImService.extQuotedMessage(ext));
        m.put("latitude", withdrawn ? null : FaImService.extLat(ext));
        m.put("longitude", withdrawn ? null : FaImService.extLng(ext));
        m.put("address", withdrawn ? null : FaImService.extAddress(ext));
        return m;
    }

    private Map<String, Object> memberVO(String memberId, String fallbackName, String fallbackAvatar) {
        Map<String, Object> info = imService.userInfo(memberId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", memberId);
        m.put("username", info.getOrDefault("name", fallbackName));
        m.put("name", info.getOrDefault("name", fallbackName));
        m.put("photo", info.get("photo") != null ? info.get("photo") : fallbackAvatar);
        m.put("avatar", info.get("photo") != null ? info.get("photo") : fallbackAvatar);
        // 字段别名：group-info.vue 读 userId/realname，group-members 读 officeName/position，
        // 不同页面写法不统一，这里把常见别名一并给出，避免前端各自改
        m.put("userId", memberId);
        m.put("realname", m.get("name"));
        m.put("officeName", firstNonNull(info.get("deptName"), info.get("officeName")));
        m.put("position", info.get("position"));
        return m;
    }

    /** 取第一个非空值（Map.of 不容 null，这里用可变 Map 组装） */
    private static Object firstNonNull(Object... values) {
        for (Object v : values) {
            if (v != null) {
                return v;
            }
        }
        return null;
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
}
