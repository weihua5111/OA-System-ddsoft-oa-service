package org.flowengine.application.im.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.notice.application.service.SysNoticeChannelService;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;
import org.flowengine.notice.domain.repository.sys.SysNoticeRepository;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

/**
 * 20261121-chenweihua：流程待办/抄送通知 → 「内部消息中心 + IM 助手好友消息」桥接服务。
 *
 * <p>背景：流程通知原先只写 fe_wf_subscribe_notify + WebSocket 实时推送，
 * 而顶栏铃铛列表、/notification/notification 通知页只读 fe_oa_notice，IM 会话只读 im_message，
 * 导致流程发起/提交后三处接收点都收不到持久化消息。本桥把两个持久化通道补齐：</p>
 * <ol>
 *   <li>内部消息：insert 一条 fe_oa_notice（module_code=01 流程消息，function_code=201 待办 / 204 抄送），
 *       铃铛与通知页据此展示并 join 出「待办/抄送」标签；只落库不 WS 推送——
 *       实时弹窗已由 workflow 模块既有 WebSocket 推送驱动，重复推会弹两次。</li>
 *   <li>IM 小消息：以系统「助手」账号给接收人发一条好友文本消息（复现需求截图的助手会话），
 *       走 {@link ImMessageApplicationService#sendServerFriendMessage}（服务端指定发送人，不依赖登录上下文）。</li>
 * </ol>
 *
 * <p>模块位置：im-application 同时依赖 notice-application 与 workflow-infrastructure（无循环依赖），
 * 故桥放这里；workflow 模块通过 ApplicationContext 反射调用本类（全 String 签名），不产生硬依赖。</p>
 *
 * <p>事务与失败隔离：本方法 REQUIRES_NEW 独立事务，IM 发送方法 likewise 独立事务，
 * 任一渠道失败只记 warn，不回滚调用方（流程发起/提交）主事务，也不影响另一渠道落库。
 * 两渠道均尊重接收人在「/svc/basic → 通知」里的渠道开关（msg / im，未配置默认开）。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImWorkflowNoticeBridgeService {

    /** 助手系统账号登录名（password 为 NULL，不可登录，仅作为消息发送人） */
    private static final String ASSISTANT_USER_NAME = "sys_assistant";
    /** 助手显示昵称（IM 会话列表/气泡展示名） */
    private static final String ASSISTANT_NICK_NAME = "助手";
    /** fe_oa_notice_module 模块编码：01=流程消息（与通知页 FlowTodoTab/CarbonCopyTab 的 moduleCode 一致） */
    private static final String MODULE_CODE_FLOW = "01";

    private final SysUserMapper sysUserMapper;
    private final ImMessageApplicationService imMessageApplicationService;
    private final SysNoticeRepository sysNoticeRepository;
    private final SysNoticeChannelService sysNoticeChannelService;
    private final PlatformTransactionManager transactionManager;

    /** 助手 userId 进程内缓存：避免每条通知都查一次 sys_user（volatile 保证多线程可见性） */
    private volatile String assistantUserIdCache;

    /**
     * 给接收人投递一条流程通知（内部消息 + IM 助手好友消息）。
     *
     * @param toUserId     接收人 userId
     * @param content      消息整句文案（待办/抄送标准标题）
     * @param contentUrl   点击跳转地址（流程详情页路由）
     * @param functionCode fe_oa_notice_module 功能编码：201=待办、204=抄送（决定通知页标签）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void sendWorkflowNotice(String toUserId, String content, String contentUrl, String functionCode) {
        if (toUserId == null || toUserId.isBlank() || content == null || content.isBlank()) {
            return;
        }
        String assistantId = ensureAssistantUserId();
        if (assistantId == null) {
            log.warn("[流程通知桥] 助手账号不可用，跳过投递: toUserId={}", toUserId);
            return;
        }
        // 1) 内部消息（铃铛 + 通知页）：纯落库，实时弹窗由 workflow 既有 WS 推送负责，避免重复
        try {
            if (sysNoticeChannelService.isEnabled(toUserId, SysNoticeChannelService.CHANNEL_MSG)) {
                FlowEngineSysNotice notice = new FlowEngineSysNotice();
                notice.setUserId(assistantId);
                notice.setToUserId(toUserId);
                notice.setContent(content);
                notice.setModuleCode(MODULE_CODE_FLOW);
                notice.setFunctionCode(functionCode);
                notice.setReadFlag("0");
                notice.setContentUrl(contentUrl);
                notice.setAppContentUrl("");
                notice.setCreateBy(assistantId);
                notice.setCreateTime(LocalDateTime.now());
                notice.setDelFlag("0");
                sysNoticeRepository.insert(notice);
            }
        } catch (Exception e) {
            log.warn("[流程通知桥] 内部消息落库失败（不阻断）: toUserId={}, err={}", toUserId, e.getMessage());
        }
        // 2) IM 助手好友消息（独立事务：IM 失败不会把上面内部消息的事务标记回滚）
        try {
            if (sysNoticeChannelService.isEnabled(toUserId, SysNoticeChannelService.CHANNEL_IM)) {
                imMessageApplicationService.sendServerFriendMessage(assistantId, ASSISTANT_NICK_NAME, toUserId, content);
            }
        } catch (Exception e) {
            log.warn("[流程通知桥] IM 助手消息发送失败（不阻断）: toUserId={}, err={}", toUserId, e.getMessage());
        }
    }

    /**
     * 获取（首次使用时自动创建）「助手」系统账号 userId。
     *
     * <p>并发安全：synchronized + volatile 双检锁保证单实例内只创建一次；
     * 创建动作放在 REQUIRES_NEW 的独立事务里并在锁内提交——
     * 若复用调用方事务，锁释放时事务尚未提交，并发线程查不到行会重复建号。
     * 账号 password 留 NULL（SysUserPO 无 password 字段），无法登录，仅用作发送人。</p>
     */
    private String ensureAssistantUserId() {
        String cached = assistantUserIdCache;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (assistantUserIdCache != null) {
                return assistantUserIdCache;
            }
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            String id = tx.execute(status -> {
                SysUserPO po = selectAssistant();
                if (po == null) {
                    po = new SysUserPO();
                    po.setUserName(ASSISTANT_USER_NAME);
                    po.setNickName(ASSISTANT_NICK_NAME);
                    po.setDelFlag("0");
                    // userId 由 MyBatis-Plus ASSIGN_ID 雪花生成
                    sysUserMapper.insert(po);
                    log.info("[流程通知桥] 已创建助手系统账号: userId={}", po.getUserId());
                }
                return String.valueOf(po.getUserId());
            });
            assistantUserIdCache = id;
            return id;
        }
    }

    /** 按登录名查助手账号（del_flag='0'），不存在返回 null。 */
    private SysUserPO selectAssistant() {
        return sysUserMapper.selectOne(new LambdaQueryWrapper<SysUserPO>()
                .eq(SysUserPO::getUserName, ASSISTANT_USER_NAME)
                .eq(SysUserPO::getDelFlag, "0")
                .last("limit 1"));
    }
}