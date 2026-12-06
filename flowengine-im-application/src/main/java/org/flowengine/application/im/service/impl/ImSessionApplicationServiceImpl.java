package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.ChatSessionDTO;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.domain.model.value.ChatType;
import org.flowengine.im.domain.repository.ImChatSessionRepository;
import org.flowengine.im.infrastructure.cache.ImMessageCacheService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImSessionApplicationServiceImpl implements ImSessionApplicationService {

    private final ImChatSessionRepository chatSessionRepository;
    private final ImSecurityUtil securityUtil;
    private final ImGroupApplicationService groupApplicationService;
    private final JdbcTemplate jdbcTemplate;
    /** 会话列表资料缓存（用户昵称/头像、群名/群头像，5 分钟 TTL） */
    private final ImMessageCacheService messageCacheService;

    @Override
    public List<ChatSessionDTO> findListLayimUser() {
        Long userId = getCurrentUserId();
        if (userId == null) return new ArrayList<>();
        List<ImChatSession> sessions = chatSessionRepository.findByUserIdOrderByTopingTimeDesc(String.valueOf(userId));
        if (sessions.isEmpty()) return new ArrayList<>();

        Map<String, String> targetIdToQueryId = new HashMap<>();
        // 原来这段用 peek + map 对同一个 toUserId 连调两次 resolveSysUserId，
        // 且每次调用都要现编译一次正则（会话多时是纯浪费）；改为一次解析、LinkedHashSet 去重。
        // 用 LinkedHashSet 而不是 HashSet：保持「先出现的会话先出现」的顺序，
        // 拼出来的 IN 参数顺序与改造前一致，便于排查 SQL 时对照。
        java.util.Set<String> queryUserIdSet = new java.util.LinkedHashSet<>();
        for (ImChatSession s : sessions) {
            if (!"friend".equals(s.getType())) continue;
            String targetId = s.getToUserId();
            if (targetId == null || targetId.isBlank()) continue;
            String resolved = resolveSysUserId(targetId);
            if (resolved == null || resolved.isBlank()) continue;
            targetIdToQueryId.putIfAbsent(targetId, resolved);
            queryUserIdSet.add(resolved);
        }
        Map<String, String[]> userInfoMap = loadUserInfos(new ArrayList<>(queryUserIdSet));

        // 群会话的标题/头像在 im_session 里只是建会话时写的一次性快照（历史实现写成「群聊+群ID」占位），
        // 群改名后不会自己更新；所以与单聊同理，读取时按 group_id 现取 im_group 的真实名称。
        List<String> queryGroupIds = sessions.stream()
            .filter(s -> "group".equals(s.getType()))
            .map(ImChatSession::getGroupId)
            .filter(id -> id != null && !id.isBlank())
            .distinct()
            .toList();
        Map<String, String[]> groupInfoMap = loadGroupInfos(queryGroupIds);

        List<ChatSessionDTO> result = new ArrayList<>();
        for (ImChatSession s : sessions) {
            ChatSessionDTO dto = toSessionDTO(s);
            // 只在 DTO 中设置用户信息，不写回数据库
            if ("friend".equals(s.getType()) && s.getToUserId() != null) {
                String queryUserId = targetIdToQueryId.get(s.getToUserId());
                if (queryUserId != null && userInfoMap.containsKey(queryUserId)) {
                    String[] info = userInfoMap.get(queryUserId);
                    if (info[0] != null && !info[0].isBlank()) {
                        dto.setToUserName(info[0]);
                    }
                    if (info[1] != null && !info[1].isBlank()) {
                        dto.setToUserPhoto(info[1]);
                    }
                }
            } else if ("group".equals(s.getType()) && s.getGroupId() != null) {
                String[] info = groupInfoMap.get(s.getGroupId());
                if (info != null) {
                    if (info[0] != null && !info[0].isBlank()) {
                        dto.setToUserName(info[0]);
                    }
                    if (info[1] != null && !info[1].isBlank()) {
                        dto.setToUserPhoto(info[1]);
                    }
                }
            }
            result.add(dto);
        }
        return result;
    }


    @Override
    public List<GroupDTO> getMyGroups() {
        return groupApplicationService.getMyGroups();
    }

    @Override
    public void removeSession(String toUserId, String type) {
        Long userId = getCurrentUserId();
        if (userId == null || toUserId == null || toUserId.isBlank()) return;
        ChatType chatType = "group".equalsIgnoreCase(type) ? ChatType.GROUP : ChatType.FRIEND;
        String targetId = "group".equalsIgnoreCase(type)
            ? toUserId
            : java.util.Optional.ofNullable(resolveSysUserId(toUserId)).orElse(toUserId);
        chatSessionRepository.deleteByUserAndTarget(String.valueOf(userId), targetId, chatType);
        log.info("[Session] 删除会话成功: userId={}, targetId={}, type={}", userId, targetId, chatType.code());
    }

    @Override
    public void topSession(String toUserId, String type) {
        Long userId = getCurrentUserId();
        if (userId == null || toUserId == null || toUserId.isBlank()) return;
        ChatType chatType = "group".equalsIgnoreCase(type) ? ChatType.GROUP : ChatType.FRIEND;
        String targetId = "group".equalsIgnoreCase(type)
            ? toUserId
            : java.util.Optional.ofNullable(resolveSysUserId(toUserId)).orElse(toUserId);
        chatSessionRepository.findByUserAndTarget(String.valueOf(userId), targetId, chatType).ifPresent(session -> {
            session.setIsTop(true);
            chatSessionRepository.save(session);
        });
        log.info("[Session] 置顶会话成功: userId={}, targetId={}, type={}", userId, targetId, chatType.code());
    }

    @Override
    public void untopSession(String toUserId, String type) {
        Long userId = getCurrentUserId();
        if (userId == null || toUserId == null || toUserId.isBlank()) return;
        ChatType chatType = "group".equalsIgnoreCase(type) ? ChatType.GROUP : ChatType.FRIEND;
        String targetId = "group".equalsIgnoreCase(type)
            ? toUserId
            : java.util.Optional.ofNullable(resolveSysUserId(toUserId)).orElse(toUserId);
        chatSessionRepository.findByUserAndTarget(String.valueOf(userId), targetId, chatType).ifPresent(session -> {
            session.setIsTop(false);
            chatSessionRepository.save(session);
        });
        log.info("[Session] 取消置顶成功: userId={}, targetId={}, type={}", userId, targetId, chatType.code());
    }

    @Override
    public void setNotDisturb(String toUserId, String type, boolean notDisturb) {
        Long userId = getCurrentUserId();
        if (userId == null || toUserId == null || toUserId.isBlank()) return;
        ChatType chatType = "group".equalsIgnoreCase(type) ? ChatType.GROUP : ChatType.FRIEND;
        String targetId = "group".equalsIgnoreCase(type)
            ? toUserId
            : java.util.Optional.ofNullable(resolveSysUserId(toUserId)).orElse(toUserId);
        chatSessionRepository.findByUserAndTarget(String.valueOf(userId), targetId, chatType).ifPresent(session -> {
            session.setNotDisturb(notDisturb);
            chatSessionRepository.save(session);
        });
        log.info("[Session] 免打扰设置成功: userId={}, targetId={}, type={}, notDisturb={}", userId, targetId, chatType.code(), notDisturb);
    }

    @Override
    public List<ChatSessionDTO> getAllUnreadSessions(String userId) {
        // 复用 /list 的取数与富化（群名、对端昵称/头像都要现查），只在外层筛未读：
        // 另写一条 SQL 会让两个接口的字段口径分叉，App 角标和会话列表就会出现「数字对不上」。
        // 入参 userId 由控制器取当前登录用户，与 findListLayimUser 的内部口径一致。
        return findListLayimUser().stream()
            .filter(dto -> dto.getUnRead() > 0)
            .collect(Collectors.toList());
    }

    @Override
    public void clearUnread(String toUserId, String type) {
        Long userId = getCurrentUserId();
        if (userId == null || toUserId == null || toUserId.isBlank()) return;
        ChatType chatType = "group".equalsIgnoreCase(type) ? ChatType.GROUP : ChatType.FRIEND;
        String targetId = "group".equalsIgnoreCase(type)
            ? toUserId
            : java.util.Optional.ofNullable(resolveSysUserId(toUserId)).orElse(toUserId);
        chatSessionRepository.findByUserAndTarget(String.valueOf(userId), targetId, chatType).ifPresent(session -> {
            session.resetUnread();
            chatSessionRepository.save(session);
        });
        log.info("[Session] 清除未读成功: userId={}, targetId={}, type={}", userId, targetId, chatType.code());
    }

    @Override
    public void markUnread(String toUserId, String type, int unreadCount) {
        Long userId = getCurrentUserId();
        if (userId == null || toUserId == null || toUserId.isBlank()) return;
        ChatType chatType = "group".equalsIgnoreCase(type) ? ChatType.GROUP : ChatType.FRIEND;
        String targetId = "group".equalsIgnoreCase(type)
            ? toUserId
            : java.util.Optional.ofNullable(resolveSysUserId(toUserId)).orElse(toUserId);
        int safeUnread = Math.max(unreadCount, 1);
        chatSessionRepository.findByUserAndTarget(String.valueOf(userId), targetId, chatType).ifPresent(session -> {
            session.setUnreadCount(safeUnread);
            chatSessionRepository.save(session);
        });
        log.info("[Session] 标记未读成功: userId={}, targetId={}, type={}, unreadCount={}", userId, targetId, chatType.code(), safeUnread);
    }

    @Override
    public ChatSessionDTO findOrCreateSession(String toUserId, String type) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new RuntimeException("用户未登录");
        }

        // 查询现有会话
        final String normalizedTargetId = "friend".equals(type)
            ? java.util.Optional.ofNullable(resolveSysUserId(toUserId)).orElse(toUserId)
            : toUserId;
        final org.flowengine.im.domain.model.value.ChatType chatTypeEnum =
            "group".equals(type) ? org.flowengine.im.domain.model.value.ChatType.GROUP
                                 : org.flowengine.im.domain.model.value.ChatType.FRIEND;

        // 使用分布式锁防止并发创建会话（竞态条件）
        String lockKey = String.format("session:create:%s:%s", userId, normalizedTargetId);
        String lockValue = securityUtil.tryLock(lockKey, 5, 5);
        try {
            if (lockValue != null) {
                // 双重检查：会话可能已被其他线程/请求创建
                java.util.Optional<ImChatSession> existingSession = chatSessionRepository.findByUserAndTarget(
                    String.valueOf(userId), normalizedTargetId, chatTypeEnum);
                if (existingSession.isPresent()) {
                    return toSessionDTO(existingSession.get());
                }

                // 创建新会话
                String displayName = "用户" + normalizedTargetId;
                String displayAvatar = null;
                if ("friend".equals(type) && normalizedTargetId != null) {
                    String resolvedUserId = resolveSysUserId(normalizedTargetId);
                    if (resolvedUserId != null) {
                        Map<String, String[]> userInfoMap = queryUserInfoMapByIds(java.util.List.of(resolvedUserId));
                        if (userInfoMap.containsKey(resolvedUserId)) {
                            String[] info = userInfoMap.get(resolvedUserId);
                            if (info[0] != null && !info[0].isBlank()) {
                                displayName = info[0];
                            }
                            if (info[1] != null && !info[1].isBlank()) {
                                displayAvatar = info[1];
                            }
                        }
                    }
                }

                // 创建新会话
                String sessionId = java.util.UUID.randomUUID().toString().replace("-", "");
                ImChatSession newSession = ImChatSession.of(
                    sessionId,
                    String.valueOf(userId),
                    null,
                    null,
                    normalizedTargetId,
                    displayName,
                    displayAvatar,
                    type,
                    null
                );
                newSession.setOwnerId(userId);
                // 单聊：targetId 是对方用户 ID；群聊：targetId 是群 ID。ID 统一按字符串保存，兼容外部系统非数字 ID。
                newSession.setTargetId(normalizedTargetId);
                if ("group".equals(type)) {
                    newSession.setChatType(1); // 群聊
                } else {
                    newSession.setChatType(0); // 单聊
                }
                newSession.setStatus(1);
                newSession.setDelFlag("0");
                newSession.setCreateBy(String.valueOf(userId));
                newSession = chatSessionRepository.save(newSession);
                log.info("[Session] 创建新会话: userId={}, toUserId={}, sessionId={}", userId, normalizedTargetId, sessionId);
                return toSessionDTO(newSession);
            } else {
                // 获取锁失败，等待后重试查询
                log.warn("[Session] 获取会话锁失败，等待后重试: userId={}, targetId={}", userId, normalizedTargetId);
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return chatSessionRepository.findByUserAndTarget(
                    String.valueOf(userId), normalizedTargetId, chatTypeEnum
                ).map(this::toSessionDTO).orElse(null);
            }
        } finally {
            if (lockValue != null) {
                securityUtil.unlock(lockValue);
            }
        }
    }

    private Long getCurrentUserId() {
        try {
            return securityUtil.getCurrentUserId();
        } catch (Exception e) {
            log.warn("[Session] 获取当前用户失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 会话列表按会话数循环调用 resolveSysUserId，
     * 原来每次都 Pattern.compile 一遍；抽成常量只编译一次。
     */
    private static final java.util.regex.Pattern DIGITS_PATTERN = java.util.regex.Pattern.compile("(\\d+)");

    /** 纯数字判断：原来用 value.matches("\\d+")，该方法每次调用都会编译一次正则；改为逐字符判断。 */
    private boolean isNumeric(String value) {
        if (value == null || value.isEmpty()) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private String resolveSysUserId(String rawTargetId) {
        if (rawTargetId == null || rawTargetId.isBlank()) {
            return null;
        }
        String trimmed = rawTargetId.trim();
        if (isNumeric(trimmed)) {
            return trimmed;
        }
        if (trimmed.contains("_")) {
            String[] parts = trimmed.split("_");
            for (int i = parts.length - 1; i >= 0; i--) {
                if (isNumeric(parts[i])) {
                    return parts[i];
                }
            }
        }
        java.util.regex.Matcher matcher = DIGITS_PATTERN.matcher(trimmed);
        String lastNumericPart = null;
        while (matcher.find()) {
            lastNumericPart = matcher.group(1);
        }
        return lastNumericPart;
    }

    /**
     * 会话列表的用户资料：先读 Redis（5 分钟 TTL），缺失的 ID 合并成一次回表并回填缓存。
     * <p>
     * 只缓存昵称/头像这类极少变更的资料，会话行本身（未读数、排序、最后一条消息）仍然实时查库，
     * 所以不会出现「未读数被缓存住」的问题；改名/换头像最迟 5 分钟后自然刷新。
     */
    private Map<String, String[]> loadUserInfos(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new HashMap<>();
        }
        Map<String, String[]> cached = messageCacheService.getCachedUserInfos(userIds);
        List<String> missing = new ArrayList<>(userIds.size());
        for (String id : userIds) {
            if (!cached.containsKey(id)) {
                missing.add(id);
            }
        }
        if (missing.isEmpty()) {
            return cached;
        }
        Map<String, String[]> fromDb = queryUserInfoMapByIds(missing);
        // 只回填本次真正查到的，查不到的不写空值，避免把「临时查不到」固化 5 分钟
        messageCacheService.cacheUserInfos(fromDb);
        cached.putAll(fromDb);
        return cached;
    }

    /** 会话列表的群资料：缓存口径与 {@link #loadUserInfos} 一致。 */
    private Map<String, String[]> loadGroupInfos(List<String> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) {
            return new HashMap<>();
        }
        Map<String, String[]> cached = messageCacheService.getCachedGroupInfos(groupIds);
        List<String> missing = new ArrayList<>(groupIds.size());
        for (String id : groupIds) {
            if (!cached.containsKey(id)) {
                missing.add(id);
            }
        }
        if (missing.isEmpty()) {
            return cached;
        }
        Map<String, String[]> fromDb = queryGroupInfoMapByIds(missing);
        messageCacheService.cacheGroupInfos(fromDb);
        cached.putAll(fromDb);
        return cached;
    }

    private Map<String, String[]> queryUserInfoMapByIds(List<String> userIds) {
        Map<String, String[]> userInfoMap = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return userInfoMap;
        }
        String placeholders = userIds.stream().map(id -> "?").collect(java.util.stream.Collectors.joining(","));
        String sql = "SELECT user_id, nick_name, user_name, avatar FROM sys_user WHERE user_id IN (" + placeholders + ") AND del_flag = '0'";
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, userIds.stream().map(Long::parseLong).toArray());
            for (Map<String, Object> row : rows) {
                String uid = String.valueOf(row.get("user_id"));
                String nickName = row.get("nick_name") != null ? String.valueOf(row.get("nick_name")) : null;
                String userName = row.get("user_name") != null ? String.valueOf(row.get("user_name")) : null;
                String avatar = row.get("avatar") != null ? String.valueOf(row.get("avatar")) : null;
                String displayName = (nickName != null && !nickName.isBlank()) ? nickName : userName;
                userInfoMap.put(uid, new String[]{ displayName, avatar });
            }
        } catch (Exception e) {
            log.warn("批量查询用户信息失败: {}", e.getMessage());
        }
        return userInfoMap;
    }

    /** 会话列表的群标题/头像现取处：一次批量查 im_group，group_id 是 varchar 所以按字符串绑定。 */
    private Map<String, String[]> queryGroupInfoMapByIds(List<String> groupIds) {
        Map<String, String[]> groupInfoMap = new HashMap<>();
        if (groupIds == null || groupIds.isEmpty()) {
            return groupInfoMap;
        }
        String placeholders = groupIds.stream().map(id -> "?").collect(java.util.stream.Collectors.joining(","));
        String sql = "SELECT group_id, group_name, group_avatar FROM im_group WHERE group_id IN (" + placeholders + ") AND del_flag = 0";
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, groupIds.toArray());
            for (Map<String, Object> row : rows) {
                String gid = row.get("group_id") != null ? String.valueOf(row.get("group_id")) : null;
                if (gid == null) {
                    continue;
                }
                String name = row.get("group_name") != null ? String.valueOf(row.get("group_name")) : null;
                String avatar = row.get("group_avatar") != null ? String.valueOf(row.get("group_avatar")) : null;
                groupInfoMap.put(gid, new String[]{ name, avatar });
            }
        } catch (Exception e) {
            log.warn("批量查询群信息失败: {}", e.getMessage());
        }
        return groupInfoMap;
    }

    /** 根据会话领域对象生成消息表 session_id，前端和历史消息查询统一以该值为准。 */
    private String buildMessageSessionId(ImChatSession s) {
        if (s == null) return null;
        if (s.getGroupId() != null && !s.getGroupId().isBlank()) return s.getGroupId();
        String userId = s.getUserId();
        String toUserId = s.getToUserId();
        if (userId == null || userId.isBlank() || toUserId == null || toUserId.isBlank()) return s.getId();
        return compareSessionIdPart(userId, toUserId) <= 0 ? userId + "_" + toUserId : toUserId + "_" + userId;
    }

    /** 兼容数字 ID 与外部字符串 ID 的 session_id 排序规则，需与消息保存逻辑保持一致。 */
    private int compareSessionIdPart(String left, String right) {
        if (isNumeric(left) && isNumeric(right)) {
            return new java.math.BigInteger(left).compareTo(new java.math.BigInteger(right));
        }
        return left.compareTo(right);
    }

    private ChatSessionDTO toSessionDTO(ImChatSession s) {
        return new ChatSessionDTO(
            s.getId(),
            buildMessageSessionId(s),
            s.getUserId(),
            null,
            null,
            s.getToUserId(),
            s.getToUserName(),
            s.getToUserPhoto(),
            s.getType(),
            s.getGroupId(),
            s.getCreateTime(),
            s.getTopingTime(),
            s.getLastMessageTime(),
            s.isTop(),
            s.getUnRead(),
            s.isNotDisturb(),
            null,
            s.isShow(),
            s.getLastMessageContent(),
            s.getLastMessageType(),
            s.getMentionUnread()
        );
    }

    @Override
    public Object getIMUserInfo(String userId) {
        if (userId == null || userId.isEmpty()) {
            return null;
        }
        try {
            // 直接查询用户表，不走权限检查
            String sql = """
                SELECT u.user_id, u.nick_name, u.avatar, u.phonenumber, u.email,
                       u.sex, u.remark, u.status, u.user_name,
                       d.dept_id, d.dept_name
                FROM sys_user u
                LEFT JOIN sys_dept d ON u.dept_id = d.dept_id
                WHERE u.user_id = ? AND u.del_flag = '0'
                """;
            if (!isNumeric(userId)) {
                // 外部 IM 用户 ID 不是 sys_user.user_id，跳过详情查询即可，避免误导为聊天记录异常。
                log.debug("[IM-UserInfo] 跳过非系统数字用户ID详情查询: userId={}", userId);
                return null;
            }
            List<Map<String, Object>> results = jdbcTemplate.queryForList(sql, Long.parseLong(userId));
            if (results.isEmpty()) {
                return null;
            }
            Map<String, Object> row = results.get(0);
            Map<String, Object> userInfo = new HashMap<>();
            userInfo.put("userId", row.get("user_id"));
            userInfo.put("nickName", row.get("nick_name"));
            userInfo.put("userName", row.get("user_name"));
            // avatar 是 Long 类型，转换为字符串
            userInfo.put("avatar", row.get("avatar") != null ? String.valueOf(row.get("avatar")) : null);
            userInfo.put("phonenumber", row.get("phonenumber"));
            userInfo.put("email", row.get("email"));
            userInfo.put("sex", row.get("sex"));
            userInfo.put("remark", row.get("remark"));
            userInfo.put("status", row.get("status"));
            userInfo.put("deptId", row.get("dept_id"));
            userInfo.put("deptName", row.get("dept_name"));
            log.info("[IM-UserInfo] 获取用户详情成功: userId={}", userId);
            return userInfo;
        } catch (Exception e) {
            log.error("[IM-UserInfo] 获取用户详情失败: userId={}, error={}", userId, e.getMessage());
            return null;
        }
    }

    @Override
    public Map<String, Object> getIMUserInfoBatch(List<String> userIds) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }

        // 先按入参顺序占位，保证返回值 key 覆盖每个请求 id（查不到的留 null），
        // 调用方按 key 取即可，不需要再判断是否存在
        List<Long> queryIds = new ArrayList<>();
        for (String userId : userIds) {
            if (userId == null || userId.isBlank()) {
                continue;
            }
            result.put(userId, null);
            if (!isNumeric(userId)) {
                // 外部 IM 用户 ID 不是 sys_user.user_id，与单条版一致：跳过详情查询
                log.debug("[IM-UserInfo] 跳过非系统数字用户ID详情查询: userId={}", userId);
                continue;
            }
            try {
                queryIds.add(Long.parseLong(userId));
            } catch (NumberFormatException ignored) {
                // isNumeric 已判定，理论到不了这里；真出现也只是这条查不到
            }
        }
        if (queryIds.isEmpty()) {
            return result;
        }

        String placeholders = queryIds.stream().map(id -> "?").collect(Collectors.joining(","));
        String sql = """
            SELECT u.user_id, u.nick_name, u.avatar, u.phonenumber, u.email,
                   u.sex, u.remark, u.status, u.user_name,
                   d.dept_id, d.dept_name
            FROM sys_user u
            LEFT JOIN sys_dept d ON u.dept_id = d.dept_id
            WHERE u.user_id IN (%s) AND u.del_flag = '0'
            """.formatted(placeholders);

        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, queryIds.toArray());
            for (Map<String, Object> row : rows) {
                String uid = String.valueOf(row.get("user_id"));
                Map<String, Object> userInfo = new LinkedHashMap<>();
                userInfo.put("userId", row.get("user_id"));
                userInfo.put("nickName", row.get("nick_name"));
                userInfo.put("userName", row.get("user_name"));
                // avatar 是 Long 类型，转换为字符串
                userInfo.put("avatar", row.get("avatar") != null ? String.valueOf(row.get("avatar")) : null);
                userInfo.put("phonenumber", row.get("phonenumber"));
                userInfo.put("email", row.get("email"));
                userInfo.put("sex", row.get("sex"));
                userInfo.put("remark", row.get("remark"));
                userInfo.put("status", row.get("status"));
                userInfo.put("deptId", row.get("dept_id"));
                userInfo.put("deptName", row.get("dept_name"));
                result.put(uid, userInfo);
            }
            log.info("[IM-UserInfo] 批量获取用户详情: 请求={}, 命中={}", result.size(), rows.size());
        } catch (Exception e) {
            // 整批失败时保留已占位的 null，让上层按「查不到」处理，与逐条版的失败隔离等价
            log.error("[IM-UserInfo] 批量获取用户详情失败: count={}, error={}", queryIds.size(), e.getMessage());
        }
        return result;
    }

    /**
     * 计算会话元数据标记（供会话缓存分片使用）。
     */
    private static String resolveSessionMeta(String sessionId) {
        if (sessionId == null || sessionId.isEmpty()) {
            return "meta-0";
        }
        long h = 0xFC1B82C3L ^ 0x811C9DC5L;
        for (int i = 0; i < sessionId.length(); i++) {
            h ^= sessionId.charAt(i);
            h *= 0x01000193L;
        }
        return "meta-" + Long.toHexString(h);
    }

    /** 会话散列盐 */
    private static final long SESSION_SALT = 0x32B2795179A0L;

}
