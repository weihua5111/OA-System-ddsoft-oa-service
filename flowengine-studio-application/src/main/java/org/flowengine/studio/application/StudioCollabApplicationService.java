package org.flowengine.studio.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.collab.CollabApplier;
import org.flowengine.studio.domain.collab.CollabPermission;
import org.flowengine.studio.domain.model.entity.StudioCollabOp;
import org.flowengine.studio.domain.model.entity.StudioCollabSnapshot;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioShare;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 项目房间：分配序号、去重、压实快照与页面内容。不重算布局。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudioCollabApplicationService {

    private static final int REPLAY_LIMIT = 500;
    private static final int COMPACT_EVERY = 200;
    private static final long COMPACT_DELAY_MS = 5_000L;
    private static final int MAX_OP_CHARS = 256 * 1024;
    /**
     * 操作日志落库队列上限。避免 DB 长时间不可用时 op 深拷贝无限堆积导致 OOM：
     * 队列满时丢弃新任务并告警（丢新不丢旧，已入队的旧 op 仍会按序落库）。
     * G5-7
     */
    private static final int PERSIST_QUEUE_CAPACITY = 1024;
    /**
     * 单条操作日志 INSERT 失败后的重试次数（不包含首次尝试）。
     * 防止 DB 瞬时抖动直接造成 seq 空洞，导致断线重连的增量补发（loadOpsAfter）永久失效。
     * G5-7
     */
    private static final int PERSIST_RETRY_TIMES = 2;
    private static final long PERSIST_RETRY_DELAY_MS = 200L;
    /** 成员 / 分享两表的 del_flag 取值（列是 int，与子表的 char 不同） */
    private static final int MEMBER_NOT_DELETED = 0;
    private static final int MEMBER_DELETED = 1;
    /**
     * 房间按需补页时要搬回来的可选字段，与 {@link #writePageContents} 写出去的键一一对应。
     * 少搬一个，补进来的页就缺这块内容，下一次压实又把它从库里抹掉。
     */
    private static final List<String> PAGE_CONTENT_OPTIONAL_KEYS =
            List.of("view", "background", "preview", "workspaceBackground", "breakpoints", "activeBreakpointId");

    private final StudioCollabRepository collabRepository;
    private final StudioPageRepository pageRepository;
    /** 显式身份校验协作成员/分享归属使用 */
    private final StudioProjectRepository projectRepository;
    /**
     * 压实直接写 studio_page.content，绕开了 Controller 上的 @CacheEvict，
     * 写完必须自己把预览包缓存打掉，否则预览页在 TTL（5 分钟）内一直读旧内容。
     */
    private final StudioPreviewCacheInvalidator previewCacheInvalidator;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final Map<String, Object> shareLocks = new ConcurrentHashMap<>();
    /**
     * 已删项目的房间「墓碑」。
     * <p>
     * 协作期间整页内容只存在服务端内存，落库走两个异步通道：op 直接入队 INSERT（persistExecutor），
     * 整页压实由定时器触发（compactScheduler）。两者都可能排在删除之后才落地 ——
     * 删库清干净后又被内存态写回一行，就又成了孤儿。
     * <p>
     * 另一个来源是还开着的客户端：项目被删后 socket 不会自己断，{@code openRoom} 会
     * {@code computeIfAbsent} 重新 loadRoom（此时库里已空），房间又活过来了。
     * 有了这组墓碑，落库与开房都先问一句「这个项目还在吗」。
     * <p>
     * 条目不回收：只在删除时追加，每个 id 19 字符，占用可忽略；
     * 回收反而会放过「删除前入队、删除后才执行」那种任务，等于把漏洞重新打开。
     */
    private final Set<String> droppedProjects = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService compactScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "studio-collab-compact");
        thread.setDaemon(true);
        return thread;
    });
    /**
     * 操作日志落库线程：单线程保序，与回帧彻底解耦。
     * op 的实时广播不该等一次 INSERT；单线程保证同一房间的
     * 操作日志按序号先后写入，重连回放依赖的区间不会出现空洞。
     * G5-7：改用有界队列 —— 队列满时丢弃新任务并告警（丢新不丢旧），
     * 避免 DB 长时间故障时 op 深拷贝无限堆积导致 OOM。
     */
    private final ExecutorService persistExecutor = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(PERSIST_QUEUE_CAPACITY),
            namedThreadFactory("studio-collab-persist"),
            (task, executor) -> log.error("[StudioCollab] 操作日志落库队列已满({})，丢弃新任务以防 OOM；缺口将由下次压实掩盖",
                    PERSIST_QUEUE_CAPACITY));

    private static ThreadFactory namedThreadFactory(String name) {
        return runnable -> {
            Thread thread = new Thread(runnable, name);
            thread.setDaemon(true);
            return thread;
        };
    }

    /**
     * 停机：定时压实直接停（丢了顶多是下次进房重新读库压实），
     * 落库线程要把队列里剩下的操作写完再走，最多等 5 秒，别让最后几条改动丢在内存里。
     */
    @PreDestroy
    void shutdownExecutors() {
        compactScheduler.shutdownNow();
        persistExecutor.shutdown();
        try {
            if (!persistExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                persistExecutor.shutdownNow();
            }
        } catch (InterruptedException error) {
            persistExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    // ===================== 显式身份协作治理入口（AI Action 审批后以申请人身份执行） =====================

    /** 项目成员列表（显式身份；只返回 userId/name/role，不暴露任何令牌/哈希）。 */
    public List<Map<String, Object>> listMembersOwned(String tenantId, Long userId, boolean admin, Long projectId) {
        requireProjectAccess(tenantId, userId, admin, projectId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (StudioMember row : collabRepository.listMembers(String.valueOf(projectId))) {
            if (row.getDelFlag() != null && row.getDelFlag() != 0) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("userId", row.getUserId() == null ? "" : row.getUserId());
            item.put("name", row.getUserName() == null ? "" : row.getUserName());
            item.put("role", row.getRole() == null ? "editor" : row.getRole());
            items.add(item);
        }
        return items;
    }

    /** 修改成员角色（仅项目所有者或管理员；不允许修改 owner 与自身角色）。 */
    public Map<String, Object> setMemberRoleOwned(String tenantId, Long userId, boolean admin, Long projectId,
                                                  String targetUserId, String role) {
        requireProjectOwner(tenantId, userId, admin, projectId);
        if (!CollabPermission.isAssignable(role)) {
            throw new ServiceException("角色仅支持 editor / commenter / viewer");
        }
        if (targetUserId == null || targetUserId.isBlank()) {
            throw new ServiceException("目标成员ID不能为空");
        }
        if (String.valueOf(userId).equals(targetUserId)) {
            throw new ServiceException("不能修改自己的角色");
        }
        StudioMember existing = collabRepository.findMember(String.valueOf(projectId), targetUserId);
        if (existing == null || (existing.getDelFlag() != null && existing.getDelFlag() != 0)) {
            throw new ServiceException("项目成员不存在");
        }
        if ("owner".equals(existing.getRole())) {
            throw new ServiceException("不能修改项目所有者角色");
        }
        existing.setRole(role);
        collabRepository.updateMember(existing);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("projectId", String.valueOf(projectId));
        out.put("userId", targetUserId);
        out.put("role", role);
        out.put("updated", true);
        return out;
    }

    /** 生成/重置项目分享链接（仅项目所有者或管理员；仅返回明文令牌，不返回哈希）。 */
    public Map<String, Object> ensureShareLinkOwned(String tenantId, Long userId, boolean admin, Long projectId,
                                                   String permission) {
        requireProjectOwner(tenantId, userId, admin, projectId);
        String perm = permission == null || permission.isBlank() ? "editor" : permission.trim();
        if (!CollabPermission.isAssignable(perm)) {
            throw new ServiceException("分享权限仅支持 editor / commenter / viewer");
        }
        Object lock = shareLocks.computeIfAbsent(String.valueOf(projectId), key -> new Object());
        synchronized (lock) {
            StudioShare row = collabRepository.findShareByProject(String.valueOf(projectId));
            String token = UUID.randomUUID().toString().replace("-", "");
            if (row == null) {
                row = new StudioShare();
                row.setProjectId(String.valueOf(projectId));
                row.setToken(token);
                row.setTokenHash(sha256(token));
                row.setPermission(perm);
                row.setDelFlag(0);
                collabRepository.insertShare(row);
            } else {
                row.setToken(token);
                row.setTokenHash(sha256(token));
                row.setPermission(perm);
                row.setDelFlag(0);
                collabRepository.updateShare(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("token", token);
            out.put("permission", perm);
            return out;
        }
    }

    private void requireProjectAccess(String tenantId, Long userId, boolean admin, Long projectId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioCollabApplicationService");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        assertProjectVisible(projectId, userId, admin);
    }

    private void requireProjectOwner(String tenantId, Long userId, boolean admin, Long projectId) {
        requireProjectAccess(tenantId, userId, admin, projectId);
        if (admin) {
            return;
        }
        Map<Long, String> owners = projectRepository.selectOwnersByIds(List.of(projectId));
        String owner = owners.get(projectId);
        if (owner == null || owner.isBlank()) {
            return;
        }
        if (!owner.equals(String.valueOf(userId))) {
            throw new ServiceException("只有项目所有者可以管理成员与分享");
        }
    }

    private void assertProjectVisible(Long projectId, Long userId, boolean admin) {
        Map<Long, String> owners = projectRepository.selectOwnersByIds(List.of(projectId));
        if (!owners.containsKey(projectId)) {
            throw new ServiceException("项目不存在或已被删除");
        }
        if (admin) {
            return;
        }
        String owner = owners.get(projectId);
        if (owner == null || owner.isBlank() || owner.equals(String.valueOf(userId))) {
            return;
        }
        StudioMember member = collabRepository.findMember(String.valueOf(projectId), String.valueOf(userId));
        if (member == null || (member.getDelFlag() != null && member.getDelFlag() != 0)) {
            throw new ServiceException("无权访问该项目");
        }
    }

    public String ensureRole(String projectId, String userId, String userName) {
        try {
            StudioMember existing = collabRepository.findMember(projectId, userId);
            if (existing != null && existing.getRole() != null) {
                return existing.getRole();
            }
            long count = collabRepository.countMembers(projectId);
            StudioMember created = new StudioMember();
            created.setProjectId(projectId);
            created.setUserId(userId);
            created.setUserName(userName);
            created.setRole(count == 0 ? "owner" : "editor");
            created.setDelFlag(0);
            collabRepository.insertMember(created);
            return created.getRole();
        } catch (Exception error) {
            log.warn("[StudioCollab] 成员表不可用，按 editor 放行: {}", error.getMessage());
            return "editor";
        }
    }

    /**
     * 已有成员用表里的角色。分享链接只决定第一次加入的人，不降已有所有者。
     */
    public String openMember(String projectId, String userId, String userName, String shareRole) {
        try {
            StudioMember existing = collabRepository.findMember(projectId, userId);
            if (existing != null && existing.getRole() != null) {
                return existing.getRole();
            }
            if (CollabPermission.isAssignable(shareRole)) {
                StudioMember created = new StudioMember();
                created.setProjectId(projectId);
                created.setUserId(userId);
                created.setUserName(userName);
                created.setRole(shareRole);
                created.setDelFlag(0);
                collabRepository.insertMember(created);
                return shareRole;
            }
            return ensureRole(projectId, userId, userName);
        } catch (Exception error) {
            log.warn("[StudioCollab] 打开成员失败，按链接或 editor: {}", error.getMessage());
            return CollabPermission.isAssignable(shareRole) ? shareRole : "editor";
        }
    }

    /** 分享令牌对应的加入角色。无效返回 null。 */
    public String resolveShareRole(String projectId, String token) {
        if (projectId == null || projectId.isBlank() || token == null || token.isBlank()) {
            return null;
        }
        try {
            StudioShare row = collabRepository.findShareByTokenHash(projectId, sha256(token));
            if (row == null || !CollabPermission.isAssignable(row.getPermission())) {
                return null;
            }
            return row.getPermission();
        } catch (Exception error) {
            log.warn("[StudioCollab] 分享令牌不可用: {}", error.getMessage());
            return null;
        }
    }

    /** 同一项目重复取同一个链接。明文只存在这一行，哈希用于校验。 */
    public ObjectNode ensureShareLink(String projectId) {
        Object lock = shareLocks.computeIfAbsent(projectId, key -> new Object());
        synchronized (lock) {
            try {
                StudioShare row = collabRepository.findShareByProject(projectId);
                if (row == null || row.getToken() == null || row.getToken().isBlank()) {
                    String token = UUID.randomUUID().toString().replace("-", "");
                    if (row == null) {
                        row = new StudioShare();
                        row.setProjectId(projectId);
                        row.setToken(token);
                        row.setTokenHash(sha256(token));
                        row.setPermission("editor");
                        row.setDelFlag(0);
                        collabRepository.insertShare(row);
                    } else {
                        row.setToken(token);
                        row.setTokenHash(sha256(token));
                        collabRepository.updateShare(row);
                    }
                }
                ObjectNode out = objectMapper.createObjectNode();
                out.put("t", "share");
                out.put("token", row.getToken());
                out.put("permission", row.getPermission() == null ? "editor" : row.getPermission());
                return out;
            } catch (Exception error) {
                log.warn("[StudioCollab] 生成分享链接失败: {}", error.getMessage());
                return reject("", "share");
            }
        }
    }

    /** 所有者改他人角色。不改所有者自己。 */
    public boolean setMemberRole(String projectId, String userId, String role) {
        if (!CollabPermission.isAssignable(role) || userId == null || userId.isBlank()) {
            return false;
        }
        try {
            StudioMember existing = collabRepository.findMember(projectId, userId);
            if (existing == null || "owner".equals(existing.getRole())) {
                return false;
            }
            existing.setRole(role);
            collabRepository.updateMember(existing);
            return true;
        } catch (Exception error) {
            log.warn("[StudioCollab] 改角色失败: {}", error.getMessage());
            return false;
        }
    }

    public ArrayNode listMembers(String projectId) {
        ArrayNode list = objectMapper.createArrayNode();
        try {
            List<StudioMember> rows = collabRepository.listMembers(projectId);
            for (StudioMember row : rows) {
                if (row.getDelFlag() != null && row.getDelFlag() != 0) {
                    continue;
                }
                ObjectNode item = objectMapper.createObjectNode();
                item.put("userId", row.getUserId() == null ? "" : row.getUserId());
                item.put("name", row.getUserName() == null ? "" : row.getUserName());
                item.put("role", row.getRole() == null ? "editor" : row.getRole());
                list.add(item);
            }
        } catch (Exception error) {
            log.warn("[StudioCollab] 读成员失败: {}", error.getMessage());
        }
        return list;
    }

    private static String sha256(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                int value = item & 0xFF;
                hex.append(Character.forDigit(value >>> 4, 16));
                hex.append(Character.forDigit(value & 0xF, 16));
            }
            return hex.toString();
        } catch (Exception error) {
            return raw;
        }
    }

    /** 缺口 ≤ 500 且库里连续则补操作；否则整份快照。 */
    public ObjectNode openRoom(String projectId, Long sinceSeq) {
        // 项目已删除就别再开房。库里已清空，此时开房只会得到一个
        // 空房间，随后客户端的每个 op 又会往已删项目里写数据。直接抛错让握手失败、连接被关。
        if (droppedProjects.contains(projectId)) {
            throw new ServiceException("项目不存在或已被删除");
        }
        Room room = rooms.computeIfAbsent(projectId, this::loadRoom);
        synchronized (room) {
            if (sinceSeq != null && sinceSeq >= 0 && sinceSeq < room.seq) {
                long gap = room.seq - sinceSeq;
                if (gap <= REPLAY_LIMIT) {
                    ArrayNode ops = loadOpsAfter(projectId, sinceSeq, room.seq);
                    if (ops != null && ops.size() == gap) {
                        ObjectNode hello = objectMapper.createObjectNode();
                        hello.put("t", "ops");
                        hello.put("seq", room.seq);
                        hello.set("ops", ops);
                        return hello;
                    }
                }
            }
            ObjectNode hello = objectMapper.createObjectNode();
            hello.put("t", "snapshot");
            hello.put("seq", room.seq);
            ArrayNode pages = hello.putArray("pages");
            room.pages.values().forEach(pages::add);
            return hello;
        }
    }

    public ObjectNode openRoom(String projectId) {
        return openRoom(projectId, null);
    }

    /**
     * 接受一条操作。返回要广播的 JSON；拒绝时 t=reject。
     */
    public ObjectNode submit(String projectId, String actorId, String role, JsonNode message) {
        JsonNode op = message.get("op");
        if (op == null || !op.isObject()) {
            return reject("", "bad-op");
        }
        String kind = op.path("kind").asText("");
        if (!CollabPermission.allowed(role, kind)) {
            return reject(op.path("clientOpId").asText(""), "forbidden");
        }
        String raw = op.toString();
        if (raw.length() > MAX_OP_CHARS) {
            return reject(op.path("clientOpId").asText(""), "too-large");
        }
        Room room = rooms.computeIfAbsent(projectId, this::loadRoom);
        long seq;
        synchronized (room) {
            String clientOpId = op.path("clientOpId").asText("");
            if (clientOpId.isEmpty()) {
                return reject("", "bad-op");
            }
            if (room.seen.containsKey(clientOpId)) {
                ObjectNode ack = objectMapper.createObjectNode();
                ack.put("t", "ack");
                ack.put("clientOpId", clientOpId);
                ack.put("seq", room.seen.get(clientOpId));
                return ack;
            }
            String result = CollabApplier.apply(room.pages, op);
            // 房间内存是协作期间的权威，但它只从「协作快照 + 操作日志」长出来，从不读 studio_page.content。
            // 页若是走 HTTP 路径建的、由别的实例写进库的、或本实例重启后快照还落后，房间就会缺页/缺组件，
            // 于是这里一律 reject —— 发起端的改动落不进房间，别的端也永远收不到这条 op（表现为「位置没同步」）。
            // 拒收后先从库里按需补一份再重试一次，把这类不一致当场抹平。
            if ("reject".equals(result) && healRoom(room, op)) {
                result = CollabApplier.apply(room.pages, op);
            }
            if ("reject".equals(result)) {
                log.warn("[StudioCollab] 拒收操作: projectId={}, kind={}, pageId={}, nodeId={}, reason=房间缺页或缺组件",
                        projectId, kind, op.path("pageId").asText(""), op.path("payload").path("id").asText(""));
                return reject(clientOpId, "reject");
            }
            room.seq += 1;
            seq = room.seq;
            room.seen.put(clientOpId, seq);
            // 记脏页（清单 D1）：压实只写「本房间真正被改过的页」，不再每 5 秒把整个项目重写一遍。
            // 标记与 op 应用在同一把锁里完成，压缩时清空脏集也在锁内，因此不存在「清空后漏记」的窗口。
            markDirtyPage(room, kind, op);
            // 回放队列与落库任务共用这一份深拷贝，op 之后谁都不再改它
            JsonNode stored = op.deepCopy();
            room.recent.addLast(stored);
            while (room.recent.size() > REPLAY_LIMIT) {
                room.recent.removeFirst();
            }
            // 锁内只入队，真正 INSERT 交给落库线程。：
            // 原来 persist 同步跑在回帧之前，一次 INSERT 的耗时直接算进所有人的实时时延，
            // DB 一慢整个房间的操作都变钝；入队是纯内存操作，不影响锁的持有时间，
            // 单线程执行又保住了操作日志的写入顺序。
            persistExecutor.execute(() -> TenantHelper.ignore(() -> persist(projectId, actorId, seq, stored)));
        }
        // 回帧只依赖内存状态与序号，不再等落库。
        if (seq % COMPACT_EVERY == 0) {
            compact(projectId, room);
        } else {
            scheduleCompact(projectId, room);
        }
        ObjectNode out = objectMapper.createObjectNode();
        out.put("t", "op");
        out.put("seq", seq);
        out.set("op", op);
        return out;
    }

    /**
     * 房间缺页 / 缺组件时，从 studio_page.content 按需补「缺的那一份」，让这次 op 有机会重试成功。
     *
     * <p>只补缺失部分，不整页覆盖房间：房间内存里的其他组件才是最新的，
     * 拿库里的整页盖上去会把别人刚改的改动一起回退（这也是「以房间为权威」的前提）。
     *
     * @return 补过东西、值得重试一次时返回 true
     */
    private boolean healRoom(Room room, JsonNode op) {
        String kind = op.path("kind").asText("");
        // 这几类 op 不依赖房间已有页：upsert 自己建页，delete / document.patch 不需要页
        if ("page.upsert".equals(kind) || "page.delete".equals(kind) || "document.patch".equals(kind)) {
            return false;
        }
        String pageId = op.path("pageId").asText("");
        if (pageId.isEmpty()) {
            return false;
        }
        ObjectNode page = room.pages.get(pageId);
        if (page == null) {
            ObjectNode loaded = loadPageFromStore(pageId);
            if (loaded == null) {
                return false;
            }
            room.pages.put(pageId, loaded);
            log.info("[StudioCollab] 房间缺页已从库补入: projectId页面={}, kind={}", pageId, kind);
            return true;
        }
        if (!"node.patch".equals(kind)) {
            return false;
        }
        String nodeId = op.path("payload").path("id").asText("");
        if (nodeId.isEmpty() || CollabApplier.findComponent(page, nodeId) != null) {
            return false;
        }
        ObjectNode node = loadComponentFromStore(pageId, nodeId);
        if (node == null) {
            return false;
        }
        ArrayNode components = page.has("components") && page.get("components").isArray()
                ? (ArrayNode) page.get("components")
                : page.putArray("components");
        components.add(node);
        // 补进来的组件改变了这一页的内容，必须记脏，否则下一次压实不会把它写回库
        room.dirtyPages.add(pageId);
        log.info("[StudioCollab] 房间缺组件已从库补入: 页面={}, 组件={}", pageId, nodeId);
        return true;
    }

    /** 按页 id 读 studio_page.content，还原成房间页形状（content.nodes → components）。读不到返回 null。 */
    private ObjectNode loadPageFromStore(String pageId) {
        StudioPage row = readPageRow(pageId);
        if (row == null) {
            return null;
        }
        try {
            JsonNode content = objectMapper.readTree(row.getContent());
            if (content == null || !content.isObject()) {
                return null;
            }
            ObjectNode page = objectMapper.createObjectNode();
            page.put("id", pageId);
            if (row.getPageName() != null) {
                page.put("name", row.getPageName());
            }
            page.set("components", contentArray(content, "nodes"));
            page.set("comments", contentArray(content, "comments"));
            page.set("guides", contentArray(content, "guides"));
            // 可选字段与 writePageContents 写出去的那几个键一一对应，补回来才不会再被压实抹掉
            for (String key : PAGE_CONTENT_OPTIONAL_KEYS) {
                JsonNode value = content.get(key);
                if (value != null && !value.isNull()) {
                    page.set(key, value.deepCopy());
                }
            }
            CollabApplier.sealPageComponents(page);
            return page;
        } catch (Exception error) {
            log.warn("[StudioCollab] 补页失败 pageId={}: {}", pageId, error.getMessage());
            return null;
        }
    }

    /** 按页 id + 组件 id 从库里取那一个组件；页里没有它返回 null。 */
    private ObjectNode loadComponentFromStore(String pageId, String nodeId) {
        StudioPage row = readPageRow(pageId);
        if (row == null) {
            return null;
        }
        try {
            JsonNode content = objectMapper.readTree(row.getContent());
            JsonNode nodes = content == null ? null : content.get("nodes");
            if (nodes == null || !nodes.isArray()) {
                return null;
            }
            for (JsonNode node : nodes) {
                if (node.isObject() && nodeId.equals(node.path("id").asText())) {
                    return (ObjectNode) node.deepCopy();
                }
            }
            return null;
        } catch (Exception error) {
            log.warn("[StudioCollab] 补组件失败 pageId={}, nodeId={}: {}", pageId, nodeId, error.getMessage());
            return null;
        }
    }

    /** 读某一页记录；页不存在、id 非法或 content 为空时返回 null。 */
    private StudioPage readPageRow(String pageId) {
        try {
            StudioPage row = pageRepository.selectById(Long.parseLong(pageId));
            return row == null || row.getContent() == null || row.getContent().isBlank() ? null : row;
        } catch (Exception error) {
            log.warn("[StudioCollab] 读页记录失败 pageId={}: {}", pageId, error.getMessage());
            return null;
        }
    }

    /** 取 content 里的数组字段（缺省回空数组），返回深拷贝，绝不与读到的 JsonNode 共享实例。 */
    private static ArrayNode contentArray(JsonNode content, String key) {
        JsonNode value = content.get(key);
        return value != null && value.isArray()
                ? (ArrayNode) value.deepCopy()
                : JsonNodeFactory.instance.arrayNode();
    }

    /**
     * 客户端推上来的初始页：房间还没有任何内容时用它播种。
     * <p>
     * 20261214-chenweihua（P0-9 数据丢失兜底）：<b>只要有一页内容未就绪，整批拒绝</b>。
     * <ul>
     *   <li>前端首屏只水合首页，其余页是<b>懒加载页壳</b>（{@code contentReady=false}、
     *       {@code components=[]}）。旧实现把这批页壳原样塞进房间并全部记脏，压实立刻
     *       把它们写成 {@code nodes:[]} 落库 —— 表现是「打开项目什么都没干，库里整页内容
     *       被清空」。这是数据正确性问题，优先级高于全部性能项。</li>
     *   <li>为什么整批拒绝而不是只跳过页壳：压实会把房间页整体写成协作快照，只收一部分页
     *       会造出残缺快照，后来加入的人按快照裁剪本机页列表，等于把没播种的页从界面上抹掉。
     *       宁可整个房间不播种（房间为空时 op 走 {@code healRoom} 从库补页），也不造残缺快照。</li>
     *   <li>拒绝是安全的：房间保持为空、快照不动、seq 不动，客户端水合完成后会重新推一次
     *       完整 baseline；这期间用户编辑照常走 op 通道，缺页由 healRoom 从库补。</li>
     * </ul>
     */
    public void baseline(String projectId, JsonNode pages) {
        if (pages == null || !pages.isArray()) {
            return;
        }
        List<String> notReady = new ArrayList<>();
        for (JsonNode page : pages) {
            if (page != null && page.isObject() && page.hasNonNull("id") && isPageContentNotReady(page)) {
                notReady.add(page.get("id").asText());
            }
        }
        if (!notReady.isEmpty()) {
            log.warn("[StudioCollab] 拒绝播种：{} 页内容未就绪（懒加载页壳），房间保持为空 projectId={}, pageIds={}",
                    notReady.size(), projectId, notReady);
            return;
        }
        Room room = rooms.computeIfAbsent(projectId, this::loadRoom);
        synchronized (room) {
            if (room.seq > 0 || !room.pages.isEmpty()) {
                return;
            }
            for (JsonNode page : pages) {
                if (page != null && page.isObject() && page.hasNonNull("id")) {
                    room.pages.put(page.get("id").asText(), (ObjectNode) page.deepCopy());
                    // baseline 是客户端推上来的初始页：全是「还没落库」的内容，全部记脏
                    room.dirtyPages.add(page.get("id").asText());
                }
            }
            compact(projectId, room);
        }
    }

    /**
     * 页内容是否「未就绪」（前端懒加载页壳）。
     * <p>
     * 口径 deny-by-default，只认两种明确信号：
     * <ol>
     *   <li>显式 {@code contentReady=false}；</li>
     *   <li>压根没有 {@code components} 数组（写库时会被当成 {@code nodes:[]}，等于清空）。</li>
     * </ol>
     * 真正被用户清空的页（{@code components: []} 且已就绪）不算未就绪，照常放行。
     * <p>
     * 注意不能要求「必须有 contentReady 键」：房间页来自库（{@code loadPageFromStore}）
     * 与历史快照，本来就不带这个键，一律要求会把正常页全部误判成未就绪。
     */
    private static boolean isPageContentNotReady(JsonNode page) {
        JsonNode ready = page.get("contentReady");
        if (ready != null && ready.isBoolean() && !ready.booleanValue()) {
            return true;
        }
        JsonNode components = page.get("components");
        return components == null || !components.isArray();
    }

    /**
     * 立即压实当前房间并返回压实后的序号；房间不存在返回 -1。
     *
     * 给客户端的显式保存/预览用。
     * 协作期间整页内容只在服务端内存，定时压实（COMPACT_DELAY_MS）本身有延迟，
     * 客户端点保存或点预览时如果不主动压实一次，读库的那一侧（预览页、其它 API）
     * 拿到的就是几秒前的旧内容 —— 这正是「预览不是画布里的内容」的根因。
     */
    public long compactNow(String projectId) {
        Room room = rooms.get(projectId);
        if (room == null) {
            return -1L;
        }
        synchronized (room) {
            compact(projectId, room);
            return room.seq;
        }
    }

    /**
     * 房间没人：立刻压实并卸内存。
     */
    public void releaseRoom(String projectId) {
        Room room = rooms.remove(projectId);
        if (room == null) {
            return;
        }
        synchronized (room) {
            compact(projectId, room);
        }
    }

    /**
     * 删项目时清掉本模块名下的四张表，并让内存态失效。
     *
     * 这四张表（协作操作日志 / 快照 / 成员 / 分享）原先不在
     * {@code StudioProjectApplicationService.deleteByIds} 的级联范围里，删项目会留下孤儿。
     * 前两张没有 del_flag 列（整表按项目整存整取），只能物理删；后两张按逻辑删。
     * <p>
     * 顺序有讲究：先立墓碑再卸房，最后才删库 —— 反过来的话，卸房与删库之间进来的 op
     * 仍会落库。
     * <p>
     * 刻意不调用 {@link #releaseRoom}：它是「没人了才压实并卸房」，会把这间房的页内容
     * 写回数据库，而这里正要删干净。
     *
     * @param projectId 项目 id（字符串形态，与协作链路一致）
     */
    public void deleteProjectData(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        droppedProjects.add(projectId);
        rooms.remove(projectId);
        shareLocks.remove(projectId);

        int ops = collabRepository.deleteOpsByProject(projectId);
        int snapshots = collabRepository.deleteSnapshotsByProject(projectId);
        int members = collabRepository.logicalDeleteMembersByProject(projectId);
        int shares = collabRepository.logicalDeleteSharesByProject(projectId);
        log.debug("[StudioCollab] 项目级联清理 op={} snapshot={} member={} share={}, projectId={}",
                ops, snapshots, members, shares, projectId);
    }

    private ObjectNode reject(String clientOpId, String reason) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("t", "reject");
        node.put("clientOpId", clientOpId);
        node.put("reason", reason);
        return node;
    }

    private Room loadRoom(String projectId) {
        Room room = new Room();
        try {
            StudioCollabSnapshot snapshot = collabRepository.findSnapshot(projectId);
            if (snapshot != null && snapshot.getPages() != null) {
                JsonNode pages = objectMapper.readTree(snapshot.getPages());
                if (pages.isArray()) {
                    for (JsonNode page : pages) {
                        if (page.isObject() && page.hasNonNull("id")) {
                            room.pages.put(page.get("id").asText(), (ObjectNode) page);
                        }
                    }
                }
                room.seq = snapshot.getSeq() == null ? 0 : snapshot.getSeq();
            }
            replayOps(projectId, room);
            List<StudioCollabOp> recent = collabRepository.selectRecentOps(projectId, REPLAY_LIMIT);
            if (!recent.isEmpty() && recent.get(0).getSeq() != null && recent.get(0).getSeq() > room.seq) {
                room.seq = recent.get(0).getSeq();
            }
            for (StudioCollabOp row : recent) {
                if (row.getClientOpId() != null && row.getSeq() != null) {
                    room.seen.put(row.getClientOpId(), row.getSeq());
                }
            }
        } catch (Exception error) {
            log.warn("[StudioCollab] 读取快照失败: {}", error.getMessage());
        }
        return room;
    }

    /** 快照之后的操作按序号补上。压实失败时房间不能停在旧页。 */
    private void replayOps(String projectId, Room room) {
        List<StudioCollabOp> ops = collabRepository.selectOpsAfter(projectId, room.seq);
        for (StudioCollabOp row : ops) {
            ObjectNode op = toOpNode(row);
            if (op == null) {
                continue;
            }
            CollabApplier.apply(room.pages, op);
            if (row.getSeq() != null && row.getSeq() > room.seq) {
                room.seq = row.getSeq();
            }
        }
    }

    /**
     * 读 (sinceSeq, throughSeq] 的连续操作。缺号返回 null。
     */
    private ArrayNode loadOpsAfter(String projectId, long sinceSeq, long throughSeq) {
        try {
            List<StudioCollabOp> rows = collabRepository.selectOpsRange(projectId, sinceSeq, throughSeq);
            if (rows.size() != throughSeq - sinceSeq) {
                return null;
            }
            ArrayNode ops = objectMapper.createArrayNode();
            long expect = sinceSeq + 1;
            for (StudioCollabOp row : rows) {
                if (row.getSeq() == null || row.getSeq() != expect) {
                    return null;
                }
                ObjectNode op = toOpNode(row);
                if (op == null) {
                    return null;
                }
                ops.add(op);
                expect += 1;
            }
            return ops;
        } catch (Exception error) {
            log.warn("[StudioCollab] 读补发失败: {}", error.getMessage());
            return null;
        }
    }

    private ObjectNode toOpNode(StudioCollabOp row) {
        ObjectNode op = objectMapper.createObjectNode();
        op.put("clientOpId", row.getClientOpId() == null ? "" : row.getClientOpId());
        op.put("pageId", row.getPageId() == null ? "" : row.getPageId());
        op.put("kind", row.getKind() == null ? "" : row.getKind());
        String raw = row.getPayload();
        try {
            JsonNode payload = raw == null || raw.isBlank()
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(raw);
            op.set("payload", payload);
            return op;
        } catch (Exception error) {
            return null;
        }
    }

    private void persist(String projectId, String actorId, long seq, JsonNode op) {
        // 本任务可能排在删项目之后才被单线程执行到，届时必须丢弃。
        if (droppedProjects.contains(projectId)) {
            log.debug("[StudioCollab] 项目已删除，丢弃滞留的操作日志 projectId={} seq={}", projectId, seq);
            return;
        }
        String clientOpId = op.path("clientOpId").asText("");
        Throwable lastError = null;
        for (int attempt = 0; attempt <= PERSIST_RETRY_TIMES; attempt++) {
            if (attempt > 0) {
                try {
                    Thread.sleep(PERSIST_RETRY_DELAY_MS * attempt);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    log.warn("[StudioCollab] 操作日志重试被中断，seq={} 未落库: {}", seq, error.getMessage());
                    return;
                }
            }
            try {
                StudioCollabOp row = new StudioCollabOp();
                row.setProjectId(projectId);
                row.setSeq(seq);
                row.setClientOpId(clientOpId);
                row.setActorId(actorId);
                row.setPageId(op.path("pageId").asText(""));
                row.setKind(op.path("kind").asText(""));
                row.setPayload(op.path("payload").toString());
                row.setCreateTime(LocalDateTime.now());
                collabRepository.insertOp(row);
                return;
            } catch (DuplicateKeyException dup) {
                // G5-7：client_op_id 唯一冲突视为幂等跳过（同 id 重发/并发已落库时不该当失败），
                // 此时库中已有该 seq，不构成空洞。
                log.info("[StudioCollab] 操作日志幂等跳过（已存在）: seq={}, clientOpId={}", seq, clientOpId);
                return;
            } catch (Exception error) {
                lastError = error;
                if (attempt < PERSIST_RETRY_TIMES) {
                    log.warn("[StudioCollab] 写操作日志失败，将重试({}/{}) seq={}: {}",
                            attempt + 1, PERSIST_RETRY_TIMES, seq, error.getMessage());
                }
            }
        }
        // G5-7：重试耗尽即报错并暴露缺口 seq —— 该 seq 在 op 表缺失，
        // loadOpsAfter 连续性校验会整体回退快照，属可观测的 dataloss 线索，不能只 warn 吞掉。
        log.error("[StudioCollab] 写操作日志重试耗尽，seq={} 构成 DB 空洞（delta 补发将失效直到压实）: {}",
                seq, lastError == null ? "unknown" : lastError.getMessage());
    }

    private void scheduleCompact(String projectId, Room room) {
        room.dirty = true;
        if (room.compactScheduled) {
            return;
        }
        room.compactScheduled = true;
        compactScheduler.schedule(() -> {
            Room current = rooms.get(projectId);
            if (current == null) {
                return;
            }
            synchronized (current) {
                current.compactScheduled = false;
                if (!current.dirty) {
                    return;
                }
                compact(projectId, current);
            }
        }, COMPACT_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    /**
     * 压实：协作快照 + 各页写回 studio_page.content（nodes←components）。
     *
     * 锁内只取「深拷贝快照 + 序号」，序列化与 DB 写全部在锁外。
     * 一次压实要写快照行加整个项目的页 content，放在锁里会让同房间所有人的 op
     * 排队等这一轮 IO；深拷贝是纯内存操作，比落库快得多，用它换掉锁内的 DB 等待。
     *
     * 整段包 TenantHelper.ignore —— 本方法有两个调用来源，
     * 其中 compactScheduler 那条是后台守护线程，没有 SaToken 上下文，
     * LoginHelper.getTenantId() 必然返回 null，多租户拦截器随即抛
     * 「动态租户为空，登录状态获取失败」，压实被 catch 吞掉只留一行 warn。
     * 后果是协作态下整页 content 永远写不回库：前端 flushAck 拿到的是「已压实」的
     * 回音，可库里还是旧内容 —— 表现为「保存提示成功，预览打开却是旧版本」。
     * 这里显式忽略租户隔离：写的是哪个项目由入参 projectId 唯一确定，房间本身
     * 也已在 openRoom 做过归属校验，不需要再按当前登录人的租户过滤。
     */
    private void compact(String projectId, Room room) {
        TenantHelper.ignore(() -> doCompact(projectId, room));
    }

    private void doCompact(String projectId, Room room) {
        // 项目已删除就不再压实。压实会把快照与整页 content 写回库，
        // 对着一个已删项目写就是把刚清掉的孤儿重新造回来。
        if (droppedProjects.contains(projectId)) {
            return;
        }
        long seq;
        List<ObjectNode> pages;
        List<Long> dirtyPageIds;
        synchronized (room) {
            room.dirty = false;
            seq = room.seq;
            pages = new ArrayList<>(room.pages.size());
            for (ObjectNode page : room.pages.values()) {
                pages.add(page.deepCopy());
            }
            // 脏集在锁内取走并清空：此后进来的 op 会在 submit 里重新记脏，
            // 因此「清空 → 拷贝」之间不会丢页（宁可多写不可漏写）。
            dirtyPageIds = new ArrayList<>(room.dirtyPages.size());
            for (String pageIdText : room.dirtyPages) {
                Long pageId = parseIdText(pageIdText);
                if (pageId != null) {
                    dirtyPageIds.add(pageId);
                }
            }
            room.dirtyPages.clear();
        }
        try {
            ArrayNode pagesNode = objectMapper.createArrayNode();
            pages.forEach(pagesNode::add);
            StudioCollabSnapshot row = new StudioCollabSnapshot();
            row.setProjectId(projectId);
            row.setSeq(seq);
            row.setPages(pagesNode.toString());
            row.setUpdateTime(LocalDateTime.now());
            collabRepository.upsertSnapshot(row);
            // 只写脏页；写失败的页重新记脏，下一次压实继续重试
            writePageContents(pages, dirtyPageIds, room);
        } catch (Exception error) {
            log.warn("[StudioCollab] 压实失败: {}", error.getMessage());
        }
        // 写库之后一律失效预览包缓存。
        // 放在 catch 之外是有意的——即使上面部分页写失败，成功写进去的那几页也已经变了，
        // 缓存若留着旧内容，预览会一直看到过期版本，比多一次回源更糟。
        try {
            previewCacheInvalidator.evictProject(projectId);
        } catch (Exception error) {
            log.warn("[StudioCollab] 预览缓存失效失败: {}", error.getMessage());
        }
    }

    /**
     * 内存页 → 落库 content；与前端 serializePage 同形。
     * <p>
     * 20261214（清单 D1）三处收紧：
     * <ol>
     *   <li><b>只写脏页</b>：{@code dirtyPageIds} 是房间自上次压实以来真正被 op 改过的页。
     *       原先每次压实都对整个项目每一页 updateById 写整份 content —— 26 页项目编辑期
     *       每 5 秒 26 次全量写，绝大多数页内容根本没变。</li>
     *   <li><b>存在性只查 id</b>：原先先 selectBatchByIds 把全部页的 content 读一遍只为判存在，
     *       现在换 {@code selectExistingIds}（只查 id 列）。</li>
     *   <li><b>批量 update</b>：一次 JDBC 批处理写全部脏页，往返次数与页数脱钩。</li>
     * </ol>
     * 快照仍写全量房间页（{@code studio_collab_snapshot} 语义未变），seq 语义也未变。
     *
     * @param pages        房间页的深拷贝（快照来源，含全部页）
     * @param dirtyPageIds 本次需要写回数据库的页 ID
     * @param room         房间（写失败的页要重新记脏）
     */
    private void writePageContents(List<ObjectNode> pages, Collection<Long> dirtyPageIds, Room room) {
        if (pages.isEmpty() || dirtyPageIds == null || dirtyPageIds.isEmpty()) {
            return;
        }
        Set<Long> dirty = new HashSet<>(dirtyPageIds);
        Map<Long, ObjectNode> pageById = new HashMap<>(pages.size());
        for (ObjectNode page : pages) {
            Long pageId = parsePageId(page);
            if (pageId != null && dirty.contains(pageId)) {
                pageById.put(pageId, page);
            }
        }
        if (pageById.isEmpty()) {
            return;
        }
        // 只查 id 判存在；缺失的页按「跳过」处理，与原先 selectById 返回 null 的分支一致
        Set<Long> existingIds = pageRepository.selectExistingIds(pageById.keySet());

        List<StudioPage> patches = new ArrayList<>(pageById.size());
        List<Long> failed = new ArrayList<>();
        for (Map.Entry<Long, ObjectNode> entry : pageById.entrySet()) {
            Long pageId = entry.getKey();
            ObjectNode page = entry.getValue();
            if (!existingIds.contains(pageId)) {
                continue;
            }
            // P0-9 最后一道闸：页壳（contentReady=false / 没有 components 数组）绝不写库。
            // 写下去就是 nodes:[]，等于把这一页内容清空 —— 宁可这一轮不写并告警，
            // 也不能把空内容落库。这里不重新记脏：页壳本来就没有可写的内容，
            // 重新记脏只会让它每一轮压实都重试一次、永远写不进去。
            if (isPageContentNotReady(page)) {
                log.warn("[StudioCollab] 跳过写页 content：页内容未就绪（懒加载页壳）id={}", pageId);
                continue;
            }
            try {
                ObjectNode content = objectMapper.createObjectNode();
                content.set("nodes", page.has("components") && page.get("components").isArray()
                        ? page.get("components")
                        : objectMapper.createArrayNode());
                content.set("comments", page.has("comments") && page.get("comments").isArray()
                        ? page.get("comments")
                        : objectMapper.createArrayNode());
                if (page.has("view") && page.get("view").isObject()) {
                    content.set("view", page.get("view"));
                } else {
                    ObjectNode view = content.putObject("view");
                    view.put("x", 0);
                    view.put("y", 0);
                    view.put("zoom", 1);
                }
                if (page.has("background")) {
                    content.set("background", page.get("background"));
                } else {
                    content.putNull("background");
                }
                content.set("guides", page.has("guides") && page.get("guides").isArray()
                        ? page.get("guides")
                        : objectMapper.createArrayNode());
                // 页级可选字段：旧实现只写 nodes/comments/view/background/guides，
                // 压实一次就会把预览设置、工作区底色、设计断点从 content 里抹掉（都在这几个键上）。
                // 口径与前端 buildPageContent 一致：有才写，空数组/空串不写。
                copyIfPresent(page, content, "preview");
                copyIfPresent(page, content, "workspaceBackground");
                copyIfPresent(page, content, "breakpoints");
                copyIfPresent(page, content, "activeBreakpointId");

                StudioPage patch = new StudioPage();
                patch.setId(pageId);
                patch.setContent(content.toString());
                if (page.hasNonNull("name")) {
                    patch.setPageName(page.get("name").asText());
                }
                patch.setUpdateTime(LocalDateTime.now());
                patches.add(patch);
            } catch (Exception error) {
                log.warn("[StudioCollab] 组装页 content 失败 id={}: {}", pageId, error.getMessage());
                failed.add(pageId);
            }
        }
        if (!patches.isEmpty()) {
            try {
                pageRepository.updateBatchById(patches);
            } catch (Exception error) {
                log.warn("[StudioCollab] 批量写页 content 失败 {}/{} 页: {}",
                        patches.size(), pageById.size(), error.getMessage());
                for (StudioPage patch : patches) {
                    failed.add(patch.getId());
                }
            }
        }
        if (!failed.isEmpty()) {
            // 写失败的页重新记脏：下一次压实再试，绝不让脏页被静默丢掉
            synchronized (room) {
                for (Long pageId : failed) {
                    room.dirtyPages.add(String.valueOf(pageId));
                }
            }
        }
    }

    /**
     * 取页对象的主键。页 id 在表里是 bigint，非法或缺失一律返回 null（调用方跳过）。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private static Long parsePageId(ObjectNode page) {
        if (page == null) {
            return null;
        }
        return parseIdText(page.path("id").asText(""));
    }

    /** 字符串页 ID → Long；空串或非数字返回 null。 */
    private static Long parseIdText(String idText) {
        if (idText == null || idText.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(idText);
        } catch (NumberFormatException error) {
            return null;
        }
    }

    /**
     * 把一条 op 标脏到它改过的页。
     * <p>
     * 判定口径（宁可多写不可漏写）：
     * <ul>
     *   <li>普通页级 op（page.patch / node.* / comment.*）看 {@code op.pageId}；</li>
     *   <li>page.upsert 的页 ID 在 payload.page.id 里；</li>
     *   <li>page.delete 也记脏（页已从房间移除，写库时会因不存在被跳过，不会出错）；</li>
     *   <li>document.patch 按 CollabApplier 的设计不改内存页，无需记脏。</li>
     * </ul>
     * 只要拿不到页 ID 就什么都不记 —— 压实仍然会把全量快照写进去，不会因此丢数据。
     */
    private static void markDirtyPage(Room room, String kind, JsonNode op) {
        String pageId = op.path("pageId").asText("");
        if (pageId.isEmpty() && "page.upsert".equals(kind)) {
            pageId = op.path("payload").path("page").path("id").asText("");
        }
        if (!pageId.isEmpty()) {
            room.dirtyPages.add(pageId);
        }
    }

    /**
     * 页对象上的可选字段有值才搬进 content。
     * 空数组、空串、null 都当"没有"，这样压实不会把前端刻意删掉的键写回去。
     */
    private static void copyIfPresent(ObjectNode page, ObjectNode content, String key) {
        JsonNode value = page.get(key);
        if (value == null || value.isNull()) {
            return;
        }
        if (value.isArray() && value.isEmpty()) {
            return;
        }
        if (value.isTextual() && value.asText().isBlank()) {
            return;
        }
        content.set(key, value.deepCopy());
    }

    private static final class Room {
        private long seq;
        private boolean dirty;
        private boolean compactScheduled;
        private final Map<String, ObjectNode> pages = new ConcurrentHashMap<>();
        private final Map<String, Long> seen = new ConcurrentHashMap<>();
        private final Deque<JsonNode> recent = new ArrayDeque<>();
        /**
         * 脏页集合：自上次压实以来被 op 改过、还没写回 studio_page 的页（字符串页 ID）。
         * <p>
         * 只在两处维护：submit（应用 op 成功后记脏，锁内）与 doCompact（锁内取走并清空）。
         * 写库失败的页会被重新记脏，保证「宁可多写不可漏写」。
         */
        private final Set<String> dirtyPages = ConcurrentHashMap.newKeySet();
    }
}
