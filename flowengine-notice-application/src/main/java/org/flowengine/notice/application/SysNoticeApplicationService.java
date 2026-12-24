package org.flowengine.notice.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.sse.utils.SseMessageUtils;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.common.websocket.utils.WebSocketUtils;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;
import org.flowengine.notice.domain.model.entity.SysNoticeModule;
import org.flowengine.notice.domain.model.entity.SysUserChannelConfig;
import org.flowengine.notice.domain.repository.sys.SysNoticeRepository;
import org.flowengine.notice.domain.repository.sys.SysModuleRepository;
import org.flowengine.notice.domain.repository.sys.SysOptionsRepository;
import org.flowengine.notice.domain.repository.sys.SysUserQueryRepository;
import org.flowengine.notice.domain.repository.sys.SysNoticeChannelRepository;
import org.flowengine.notice.application.service.ImNoticeDispatcher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 站内信/消息通知 Service（对齐旧项目 OaNoticeController）
 * <p>
 * 核心能力：
 * 1. 消息 CRUD + 已读管理
 * 2. 实时推送（WebSocket 在线 / SSE 离线兜底）
 * 3. 模块管理 + 用户选项
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysNoticeApplicationService {

    /** 渠道键：IM 即时消息 */
    private static final String CHANNEL_IM = "im";

    private final SysNoticeRepository noticeRepository;
    private final SysModuleRepository moduleRepository;
    private final SysOptionsRepository optionsRepository;
    private final SysNoticeChannelRepository channelRepository;
    private final ImNoticeDispatcher imNoticeDispatcher;
    /** 接收人存在性校验（同租户且未逻辑删除） */
    private final SysUserQueryRepository sysUserQueryRepository;

    // ==================== 模块管理 ====================

    public List<SysNoticeModule> findModuleList(String optionType) {
        return moduleRepository.findList(optionType);
    }

    @Transactional(rollbackFor = Exception.class)
    public void addModule(SysNoticeModule module, String userId) {
        if (moduleRepository.isExists(module.getName(), module.getCode(), module.getOptionType())) {
            throw new IllegalStateException("模块名称或编码已存在");
        }
        module.initForCreate(userId);
        moduleRepository.insert(module);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delModule(String id) {
        moduleRepository.deleteById(id);
    }

    // ==================== 用户选项 ====================

    public List<SysNoticeModule> findOptionsList(String userId, String optionType) {
        // 用户自定义配置覆盖系统默认（合并口径在实体，仓储调用顺序保持先模块后选项）
        return SysNoticeModule.mergeUserOptions(
                moduleRepository.findList(optionType),
                optionsRepository.findList(userId, optionType));
    }

    @Transactional(rollbackFor = Exception.class)
    public void initUserNoticeOption(String userId, String optionType, String user) {
        optionsRepository.deleteByUserId(userId, optionType);
        optionsRepository.initFromModule(userId, optionType, user);
    }

    // ==================== 消息查询 ====================

    public List<Map<String, Object>> findSystemNoticeList(String userId, String optionType) {
        return noticeRepository.findSystemNoticeList(userId, optionType);
    }

    public List<Map<String, Object>> findNoticeList(String userId, String toUserId,
            String moduleCode, String functionCode, String readFlag,
            String content, String optionType) {
        return noticeRepository.findNoticeList(userId, toUserId, moduleCode, functionCode,
                readFlag, content, optionType);
    }

    public List<Map<String, Object>> findTotalNoticeList(String userId, String optionType) {
        return noticeRepository.findTotalNoticeList(userId, optionType);
    }

    public List<Map<String, Object>> findUnreadCountList(String userId, String optionType) {
        return noticeRepository.findUnreadCountList(userId, optionType);
    }

    // 透传模块/功能/内容过滤与分页参数，返回 {data, totalCount}
    public Map<String, Object> findPcTotalNoticeList(String userId, String optionType, String readFlag,
            String moduleCode, String functionCode, String content, Integer pageNo, Integer pageSize) {
        return noticeRepository.findPcTotalNoticeList(userId, optionType, readFlag,
                moduleCode, functionCode, content, pageNo, pageSize);
    }

    public List<Map<String, Object>> findNoticeAssemblyList(String userId, String toUserId,
            String moduleCode, String functionCode, String readFlag, String content) {
        return noticeRepository.findNoticeAssemblyList(userId, toUserId, moduleCode,
                functionCode, readFlag, content);
    }

    // ==================== 标记已读 / 未读统计 ====================

    /**
     * 单条标记已读
     */
    @Transactional(rollbackFor = Exception.class)
    public void readNotice(Long id) {
        FlowEngineSysNotice n = new FlowEngineSysNotice();
        n.setId(id);
        n.markRead();
        noticeRepository.updateById(n);
    }

    /**
     * 全部标记已读
     */
    @Transactional(rollbackFor = Exception.class)
    public void markAllAsRead(String userId) {
        noticeRepository.markAllAsRead(userId);
    }

    /**
     * 查询未读总数 + 未读消息ID列表（对齐旧项目 findUnReadTotal）
     */
    public Map<String, Object> findUnReadTotal(String userId) {
        int count = noticeRepository.countUnread(userId);
        List<Long> idList = noticeRepository.findUnReadIdList(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", count);
        result.put("idList", idList);
        return result;
    }

    public int findUnReadCount(String userId) {
        return noticeRepository.countUnread(userId);
    }

    // ==================== 发送消息（核心） ====================

    /**
     * 保存消息并实时推送
     * <p>
     * 推送策略：
     * 1. 消息持久化到 fe_oa_notice 表
     * 2. 尝试 WebSocket 推送（在线用户即时收到）
     * 3. 尝试 SSE 推送（作为备选通道）
     * 4. 推送失败不影响消息持久化，用户刷新仍可看到
     *
     * @param msg    消息内容 Map
     * @param userId 发送者用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveAndSendNotice(Map<String, Object> msg, String userId) {
        // 1. 构建实体并持久化（构建口径在实体，落库仍由本服务执行——写入方门禁锁定的权威插入点）
        FlowEngineSysNotice n = FlowEngineSysNotice.fromMessage(msg, userId);
        noticeRepository.insert(n);

        // 2. 实时推送（事务提交后执行，避免推送了但事务回滚）
        // 使用事务同步回调确保推送在持久化成功后执行
        pushNoticeToUser(n);

        // 3. ：站内信同步投一份到 IM。
        // 为什么放在这里而不是各业务自己调：需求是「所有通知中心的消息都要在 IM 里实时发给用户」，
        // 入口只有这一个（saveAndSendNotice），收口在这里才不会漏。
        // 是否发由接收人的 IM 开关决定（/svc/basic → 通知）。
        dispatchToIm(n, msg);
    }

    /**
     * 以指定员工身份向同租户员工发送一条站内通知（AI 能力 notice.send 的领域写入口）。
     * <p>
     * 语义对齐能力原 SQL：校验接收人存在且属于当前租户，按 moduleCode=AI / functionCode=AI_ASSISTANT
     * 落 fe_oa_notice；相比能力直插额外走既有实时推送（WS/SSE）与 IM 派发，tenant_code 显式写请求租户，
     * tenant_id 由 MP 租户拦截器按当前租户上下文注入。
     *
     * @return 已落库的通知实体（ID 已由仓储回填）
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowEngineSysNotice sendDirectNotice(String tenantId, Long fromUserId, String toUserId, String content) {
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId,
                "SysNoticeApplicationService.sendDirectNotice");
        if (fromUserId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        String target = toUserId == null ? "" : toUserId.trim();
        if (!target.matches("\\d{1,20}")) {
            throw new IllegalArgumentException("toUserId 必须是数字用户ID");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty() || text.length() > 500) {
            throw new IllegalArgumentException("content 不能为空且不超过 500 字");
        }
        if (!sysUserQueryRepository.existsActiveUser(tenant, Long.parseLong(target))) {
            throw new IllegalArgumentException("接收人不存在或不属于当前租户：" + target);
        }
        String sender = String.valueOf(fromUserId);
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("toUserId", target);
        msg.put("content", text);
        msg.put("moduleCode", "AI");
        msg.put("functionCode", "AI_ASSISTANT");
        msg.put("contentUrl", "");
        msg.put("appContentUrl", "");
        msg.put("title", "系统通知");
        FlowEngineSysNotice notice = FlowEngineSysNotice.fromMessage(msg, sender);
        notice.setTenantCode(tenant);
        noticeRepository.insert(notice);
        pushNoticeToUser(notice);
        dispatchToIm(notice, msg);
        return notice;
    }

    /**
     * 只发 IM、不发站内信。
     * <p>
     * 用于「内部消息关、IM 开」的场景：接收人关了站内信，但仍应在 IM 里收到提醒。
     */
    public void sendImNotice(String title, String content, String contentUrl,
                             String toUserId, String fromUserId) {
        if (toUserId == null || toUserId.isBlank()) {
            return;
        }
        if (!isChannelOn(toUserId, CHANNEL_IM)) {
            return;
        }
        try {
            imNoticeDispatcher.dispatch(title, content, contentUrl, toUserId, fromUserId);
        } catch (Exception e) {
            log.warn("[SysNotice] IM 消息投递失败: toUserId={}, err={}", toUserId, e.getMessage());
        }
    }

    /** 把一条已落库的站内信同步投到 IM */
    private void dispatchToIm(FlowEngineSysNotice notice, Map<String, Object> msg) {
        String toUserId = notice.getToUserId();
        if (!notice.hasImRecipient()) {
            return;
        }
        if (!isChannelOn(toUserId, CHANNEL_IM)) {
            return;
        }
        String title = FlowEngineSysNotice.resolveImTitle(msg);
        try {
            imNoticeDispatcher.dispatch(title, notice.getContent(), notice.getContentUrl(),
                    toUserId, notice.getUserId());
        } catch (Exception e) {
            log.warn("[SysNotice] IM 消息投递失败: toUserId={}, err={}", toUserId, e.getMessage());
        }
    }

    /** 渠道开关；没配过该渠道时按开启处理（判定口径在 SysUserChannelConfig） */
    private boolean isChannelOn(String userId, String channel) {
        return SysUserChannelConfig.isOn(channelRepository.findChannelSwitches(userId), channel);
    }

    // ==================== 内部方法 ====================

    /**
     * 向目标用户推送通知：**WS 与 SSE 两条都发**，不是降级关系。
     *
     * <p>原注释写「先尝试 WebSocket，再尝试 SSE，均失败则仅依赖数据库查询」，
     * 读起来像「WS 成功就不发 SSE」，但代码里两次发送各自独立 try/catch、
     * 无条件都执行。注释与实现不符，会让后来者以为已经去重过。
     *
     * <p>2026-12-11 用户决议：**保留双通道冗余投递**（不依赖判断 WS 是否真送达），
     * 由前端按通知 id 去重弹窗与列表。前端已在 notice store 的 pushMessage 里
     * 按 kind==='oa' + id 去重，只有首次收到的那次才弹窗。
     *
     * <p>因此这里**不要**改成「WS 成功就 return」：那会让只连 SSE 的客户端
     * 在 WS 发送「看起来成功」但实际未送达时收不到通知。
     * 两条都发 + 前端去重，是当前选定的口径。
     */
    private void pushNoticeToUser(FlowEngineSysNotice notice) {
        String toUserId = notice.getToUserId();
        if (!notice.hasPushRecipient()) {
            return;
        }
        // 构造推送消息体（对齐旧项目 SocketMsg 格式）
        Map<String, Object> pushMsg = new LinkedHashMap<>();
        pushMsg.put("type", "1"); // 1 = 新通知
        pushMsg.put("message", notice);
        String jsonMsg = JsonUtils.toJsonString(pushMsg);

        try {
            Long targetUserId = Long.valueOf(toUserId);
            // WebSocket 推送（在线即时送达）
            WebSocketUtils.sendMessage(targetUserId, jsonMsg);
            log.debug("WebSocket推送成功: toUserId={}", toUserId);
        } catch (NumberFormatException e) {
            log.warn("推送跳过-用户ID非数字: toUserId={}", toUserId);
        } catch (Exception e) {
            log.warn("WebSocket推送失败: toUserId={}, err={}", toUserId, e.getMessage());
        }

        // SSE 推送（备选通道，覆盖 SSE 客户端）
        try {
            Long targetUserId = Long.valueOf(toUserId);
            SseMessageUtils.sendMessage(targetUserId, jsonMsg);
            log.debug("SSE推送成功: toUserId={}", toUserId);
        } catch (NumberFormatException ignored) {
            // 已在上面记录过
        } catch (Exception e) {
            log.warn("SSE推送失败: toUserId={}, err={}", toUserId, e.getMessage());
        }
    }
}
