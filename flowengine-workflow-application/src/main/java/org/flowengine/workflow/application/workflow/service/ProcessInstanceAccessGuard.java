package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceStatusEnum;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.InstSubscribeRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 流程实例访问控制判定。
 *
 * <p>：产品要求「不是流程的新建人、办理人、监控人、被抄送人和管理权限
 * 相关的人员不能访问流程详情」。原先 {@code getProfileDetail} 完全不做任何身份校验，
 * 任何登录用户凭 instId 即可查看任意流程。</p>
 *
 * <p><b>本类判定的角色</b>：新建人、办理人、被抄送人、订阅者、管理员。</p>
 *
 * <p><b>「办理人」为什么查两个数据源</b>（：业务侧只认
 * {@code fe_wf_inst_step.deal_user} 是不够的——「我办理的」列表
 * （{@code ProcessInstanceQueryService#getMyRelateInstList}）走的是 Flowable 的
 * {@code taskAssignee + finished}。两者一旦对不齐（历史实例早于 deal_user 落库、
 * 或外部接口发起的实例没写这一列），就会出现<b>列表里点得进、详情被判 403</b>。
 * 所以办理人判定取两个来源的并集：deal_user 命中，或该用户在引擎侧存在任务记录。</p>
 *
 * <p><b>「订阅者」为什么算参与人</b>：订阅是用户自己对该实例显式表达的关注
 * （{@code POST /{instId}/subscribe}），产品语义上就是「我要盯着这条流程」，
 * 把它排除等于让用户订阅完反而打不开详情。</p>
 *
 * <p><b>「收藏」为什么不算</b>：{@code ProcessInstanceFavoriteService#favorite}
 * 自身没有归属校验，任何人都能给任意 instId 建收藏。若把收藏算进放行集合，
 * 等于开了一条「先收藏、再读」的越权通道。收藏要放行，得先给收藏接口本身加校验。</p>
 *
 * <p><b>「监控人」为什么没有</b>：全仓检索（Java 代码、枚举、表/字段注释）不存在流程实例
 * 维度的监控人概念——workflow 模块里的 {@code Monitor*} 全是管理员监控台/统计。
 * 要支持必须先有数据来源（建表 + 配置模型 + 写入链路），不属于配置读取层的改动范围。
 * 本类在 {@link #assertReadable} 中显式留了扩展位，补上数据源后在此加一个分支即可。</p>
 *
 * <p><b>与 AttachmentService 的口径差异（已知，待统一）</b>：附件模块内有一套自己的
 * {@code isInstanceParticipant} 判定，它用 {@code equals} 直接比 {@code deal_user}，
 * 对多人步骤（该列是逗号拼接串）和 loginName 形态的 starter 都会漏判。
 * 本类修正了这两点，但两处并存会造成新的口径分裂；
 * 是否把 AttachmentService 也切过来，建议先确认附件模块的回归范围再动。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceAccessGuard {

    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final InstCcRepository instCcRepository;
    private final InstSubscribeRepository instSubscribeRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final SysUserRepository sysUserRepository;

    /**
     * 断言当前登录人有权查看该流程实例，不允许则抛异常。
     *
     * <p><b>无登录会话时放行</b>：legacy 外部集成接口（ExternalUseLegacyController 等）
     * 不走 Sa-Token 登录态，自身已由 apiKey 校验拦过；在此拦截会直接打断第三方集成。
     * 用户侧接口均带 {@code @SaCheckPermission}，未登录请求根本到不了这一层。</p>
     *
     * @param instId 流程实例ID
     */
    public void assertReadable(String instId) {
        assertReadableWithRoles(instId);
    }

    /**
     * 20261201-chenweihua：判权结果连同已查到的实例、发起人、抄送行一起返回，
     * 避免详情页在判权通过后重新查同一批数据。
     *
     * 20261202-chenweihua：管理员/无会话分支补上 steps 行。原实现返回空列表，
     * buildSteps 拿到空 preloadedSteps 后 runtimeByStepDefId 全空，
     * 导致所有 BPMN 步骤被判成 wait（没有 process/finish 状态）。
     * 管理员跳过角色判定但仍然需要看到正确的步骤状态。
     * 无会话分支（legacy 外部接口）保持空列表——那条链路不走详情页步骤条。
     */
    public InstanceRoles assertReadableWithRoles(String instId) {
        checkInstanceIdPresent(instId);
        String currentUserId = currentLoginIdOrNull();
        if (currentUserId == null) {
            // legacy 外部集成链路：无会话，fail-open 放行，不带缓存行（原语义不变）
            return new InstanceRoles(false, false, false, false, null, null, List.of(), List.of());
        }
        if (SecurityUtils.isAdmin()) {
            // 管理员：跳过角色判定，但仍查 steps 让 buildSteps 正确计算 process/finish 状态
            InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            List<InstStep> steps = instStepQueryRepository.findStepsByInstId(instId);
            List<InstCc> ccRows = instCcRepository.findByInstId(instId);
            return new InstanceRoles(false, true, false, false, instInfo, null, steps, ccRows);
        }
        InstanceRoles roles = rolesOf(instId, currentUserId);
        if (!roles.participant()) {
            deny(instId, currentUserId);
        }
        return roles;
    }

    /**
     * 同 {@link #assertReadable(String)}，但<b>无登录会话时拒绝而不是放行</b>。
     *
     * <p>：供纯用户侧接口使用。这类接口的匿名面由 Sa-Token 全局
     * {@code checkLogin()} 兜住，理论上不该出现「拿不到会话」；但守卫自己再判一次，
     * 是为了让「会话取不到 ⇒ 放行」这条 fail-open 不会因为日后某个排除路径配置变动
     * 而悄悄变成越权通道。fail-open 收敛在 legacy 集成链路上——那是它成立的地方。</p>
     *
     * @param instId 流程实例ID
     */
    public void assertReadableWithSession(String instId) {
        checkInstanceIdPresent(instId);
        String currentUserId = currentLoginIdOrNull();
        if (currentUserId == null) {
            log.warn("流程详情访问被拒绝（无登录会话）: instId={}", instId);
            throw org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException
                    .instanceAccessDenied(instId);
        }
        if (SecurityUtils.isAdmin()) {
            return;
        }
        if (!isParticipant(instId, currentUserId)) {
            deny(instId, currentUserId);
        }
    }

    /** instId 为空属调用方错误，不能按「无权」处理，否则会盖掉真正的参数问题。 */
    private void checkInstanceIdPresent(String instId) {
        if (instId == null || instId.isBlank()) {
            throw org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException
                    .instanceNotFound("(empty)");
        }
    }

    private void deny(String instId, String currentUserId) {
        log.warn("流程详情访问被拒绝（非实例参与人）: instId={}, userId={}", instId, currentUserId);
        throw org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException
                .instanceAccessDenied(instId);
    }

    /**
     * 指定用户在该实例中承担的全部角色。
     *
     * <p>：权限接口需要区分粒度（删权限只给发起人+上传者，
     * 读权限才是四者全给），所以不能只暴露一个 {@code isParticipant} 布尔值——
     * 那会迫使调用方为了区分发起人而重复实现一遍判定，又回到口径分裂。</p>
     *
     * <p>：{@code handler} 由两个来源合并得出（deal_user 与引擎任务记录），
     * 新增 {@code subscriber}。调用方拿到的粒度只增不减，原有
     * {@link AttachmentService} 的 {@code starter()} / {@code participant()} 语义不变。</p>
     *
     * @param starter     是否为新建人
     * @param handler     是否为办理人（deal_user 命中或引擎侧存在任务记录）
     * @param ccUser      是否为被抄送人
     * @param subscriber  是否为订阅者
     */
    /**
     * 20261201-chenweihua：顺带带回本请求已查到的实例、发起人、抄送行，供详情页复用，
     * 原实现只回布尔值，调用方还得再查同样的行。
     */
    public record InstanceRoles(
            boolean starter,
            boolean handler,
            boolean ccUser,
            boolean subscriber,
            InstInfo instInfo,
            SysUser starterUser,
            List<InstStep> steps,
            List<InstCc> ccRows) {
        /** 是否为实例参与人（任一成立即可）。 */
        public boolean participant() {
            return starter || handler || ccUser || subscriber;
        }
    }

    /**
     * 一次查询得出全部角色，避免调用方为拿不同粒度反复查库。
     *
     * @param instId        实例ID
     * @param currentUserId 当前登录人ID
     * @return 角色集合；用户ID为空时返回全 false
     */
    public InstanceRoles rolesOf(String instId, String currentUserId) {
        if (currentUserId == null || currentUserId.isBlank()) {
            return new InstanceRoles(false, false, false, false, null, null, List.of(), List.of());
        }
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        SysUser starterUser = resolveStarterUser(instInfo == null ? null : instInfo.getStarter());
        boolean starter = instInfo != null && starterMatches(instInfo.getStarter(), currentUserId, starterUser);

        boolean handler = false;
        List<InstStep> steps = instStepQueryRepository.findStepsByInstId(instId);
        if (steps != null) {
            for (InstStep step : steps) {
                if (dealUserContains(step.getDealUser(), currentUserId)) {
                    handler = true;
                    break;
                }
            }
        }
        // deal_user 与引擎任务记录是两个独立数据源，
        // 只认前者会让「我办理的」列表里点得进的实例在详情被判 403。
        // 引擎查询只在 deal_user 未命中时执行，正常命中路径不额外发 SQL。
        if (!handler) {
            try {
                handler = flowableEngineGateway.hasTaskForUser(instId, currentUserId);
            } catch (Exception e) {
                // 引擎不可用时不能因此把已命中的判断推翻成"无权限"之外的语义：
                // 这里只记录并跳过该来源，deal_user 与抄送/订阅判定仍然生效。
                log.warn("引擎侧办理记录查询失败，跳过该判定来源: instId={}, userId={}, error={}",
                        instId, currentUserId, e.getMessage());
            }
        }

        List<InstCc> ccRows = instCcRepository.findByInstIdAndUserId(instId, currentUserId);
        boolean ccUser = ccRows != null && !ccRows.isEmpty();

        boolean subscriber = false;
        try {
            subscriber = instSubscribeRepository.existsByUserAndInst(instId, currentUserId) > 0;
        } catch (Exception e) {
            log.warn("订阅关系查询失败，跳过该判定来源: instId={}, userId={}, error={}",
                    instId, currentUserId, e.getMessage());
        }

        return new InstanceRoles(starter, handler, ccUser, subscriber, instInfo, starterUser,
                steps == null ? List.of() : steps, ccRows == null ? List.of() : ccRows);
    }

    /**
     * 断言该流程实例仍允许业务数据写入。
     *
     * <p>：产品要求「流程结束后唯一能更新的是流程日志
     * （因为会有人后访问流程是要记日志的）」。在此之前，已结束的实例仍可被写入
     * 表单数据、意见、附件——等于让历史流程的事实被后来人改写，与"可溯源"直接冲突。</p>
     *
     * <p><b>不拦操作日志</b>：日志是"谁在什么时候看过/动过"的记录，
     * 恰恰是后访问场景下最该被记下来的东西，冻结它等于毁掉审计。</p>
     *
     * @param instId 流程实例ID
     */
    public void assertWritable(String instId) {
        if (instId == null || instId.isBlank()) {
            return;
        }
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            // 实例不存在由各业务方法自己的存在性校验去报，这里不重复拦截，
            // 否则会盖掉更具体的错误信息
            return;
        }
        // 20261130-chenweihua：软删除与挂起冻结都必须挡在业务写入之前，
        // 否则列表隐藏了实例，接口调用方仍可直接写意见/附件/表单数据
        if (instInfo.getDeleteStatus() != null && instInfo.getDeleteStatus() == 1) {
            throw org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException
                    .instanceDeleted(instId);
        }
        if (instInfo.getHoldUpStatus() != null && instInfo.getHoldUpStatus() == 1) {
            throw org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException
                    .instanceFrozen(instId);
        }
        Integer status = instInfo.getStatus();
        if (ProcessInstanceStatusEnum.isTerminal(status)) {
            log.warn("实例已结束，业务写入被拒绝: instId={}, status={}", instId, status);
            throw org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException
                    .instanceAlreadyEnded(instId, status);
        }
    }

    /**
     * 判定指定用户是否参与该流程实例（新建人 / 办理人 / 被抄送人 / 订阅者）。
     *
     * <p>管理员不在此判定——那是身份维度，与「是否参与这个实例」是两回事，
     * 由 {@link #assertReadable} 单独短路。</p>
     *
     * @param instId        实例ID
     * @param currentUserId 当前登录人ID
     * @return 是否为该实例的参与人
     */
    public boolean isParticipant(String instId, String currentUserId) {
        return rolesOf(instId, currentUserId).participant();
    }

    /**
     * starter 列与当前登录人是否指向同一个人。
     *
     * <p>：{@code fe_wf_inst_info.starter} 有<b>两套口径</b>——
     * 主 UI 发起路径写数字用户 ID 的字符串，{@code ExternalUseService} 写 loginName
     * （为空时还写字面量 {@code "guest"}）。直接 {@code equals} 比较会让外部接口发起的实例
     * 的新建人永远无法通过校验，所以两种形态都要认。</p>
     */
    private boolean starterMatches(String starter, String currentUserId, SysUser owner) {
        if (starter == null || starter.isBlank()) {
            return false;
        }
        String trimmed = starter.trim();
        if (trimmed.equals(currentUserId)) {
            return true;
        }
        if (owner == null) {
            return false;
        }
        if (owner.getUserId() != null && String.valueOf(owner.getUserId()).equals(currentUserId)) {
            return true;
        }
        return owner.getUserName() != null && owner.getUserName().equals(currentUserId);
    }

    private SysUser resolveStarterUser(String starter) {
        if (starter == null || starter.isBlank()) {
            return null;
        }
        return lookupUser(starter.trim());
    }

    private SysUser lookupUser(String starter) {
        try {
            if (starter.chars().allMatch(Character::isDigit)) {
                SysUser byId = sysUserRepository.findByUserId(Long.parseLong(starter));
                if (byId != null) {
                    return byId;
                }
            }
            List<SysUser> byName = sysUserRepository.findByUserNameOrNickName(starter);
            return (byName == null || byName.isEmpty()) ? null : byName.get(0);
        } catch (Exception e) {
            log.warn("解析 starter 对应用户失败: starter={}, error={}", starter, e.getMessage());
            return null;
        }
    }

    /**
     * deal_user 列是否包含指定用户。
     *
     * <p>：该列不保证是单人。{@code SubmitPostProcessService.buildCurhandler}
     * 会把一个步骤的多个处理人用 {@code String.join(",", set)} 拼成一串写入，
     * 直接 equals 比较会让该步骤的<b>所有</b>办理人都判不出权限。
     * 这里按逗号切分后逐个比对（顺带兼容中文逗号与空格分隔）。</p>
     */
    private boolean dealUserContains(String dealUser, String currentUserId) {
        if (dealUser == null || dealUser.isBlank()) {
            return false;
        }
        if (dealUser.equals(currentUserId)) {
            return true;
        }
        Set<String> parts = new HashSet<>();
        for (String part : dealUser.split("[,，;；\\s]+")) {
            if (!part.isBlank()) {
                parts.add(part.trim());
            }
        }
        return parts.contains(currentUserId);
    }

    /** 取当前登录人ID；无登录会话（legacy 外部接口 / 内部调用）返回 null。 */
    private String currentLoginIdOrNull() {
        try {
            return LoginHelper.getUserIdStr();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 供将来「监控人」数据源就绪后扩展。
     *
     * <p>当前恒返回空——因为项目里根本不存在流程实例维度的监控人记录。
     * 保留这个方法是为了让扩展点显式可见，避免后人以为漏写了判断分支。</p>
     */
    @SuppressWarnings("unused")
    private List<String> monitorsOf(String instId) {
        return new ArrayList<>();
    }
}
