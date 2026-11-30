package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.SysUserProfileGateway;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Approval opinion service
 * Compatible with frontend /step/addopinion, /step/updateeOpinion, /step/deleteOpinion interfaces
 */
@Service
@RequiredArgsConstructor
public class OpinionApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OpinionApplicationService.class);

    private final OpinionRepository opinionRepository;
    // 实例结束后的业务写冻结
    private final ProcessInstanceAccessGuard accessGuard;
    // D3 会签意见可见性（signOpinionOption / signOpinionMaskFlag）
    private final CollaborationGateService collaborationGateService;

    /**
     * 用于根据 userId 兜底取 sys_user 表的 nick_name。
     * 用于 LoginHelper 拿不到 username 时（典型场景：token 没存 username）补救。
     *
     * 5b：原为 JdbcTemplate 直查 sys_user，改为 domain 端口
     * {@link SysUserProfileGateway}，SQL 已下移到 infrastructure 适配器。
     */
    @Autowired
    private SysUserProfileGateway sysUserProfileGateway;

    @Autowired
    private ProcessOperateLogService processOperateLogService;

    /**
     * 「首次提交意见」附加操作触发器。
     * 懒加载避免与 SubmitPostProcessService 形成 Spring 构造循环。
     */
    @Autowired
    @Lazy
    private SubmitPostProcessService submitPostProcessService;

    /**
     * Add approval opinion
     */
    @Transactional(rollbackFor = Exception.class)
    public Opinion addOpinion(String instId, String stepId, String content, String userId,
                               String userName, String opinionType) {
        return addOpinion(instId, stepId, content, userId, userName, opinionType, null);
    }

    /**
     * Add approval opinion (with attachments, 20260720 扩展)
     * <p>
     * 旧前端意见附件走 attachchgs('opi') + /opiattch/saveopiattch 单独保存；
     * 新前端为了减少前端复杂度，把意见附件 JSON 数组直接挂在意见记录的 attachments 列。
     * </p>
     * <p>
     * attachments 取 JSON 数组字符串（每个元素至少含 url/name 字段），例：
     * [{"url":"/files/xxx.pdf","name":"扫描件.pdf"}]
     * </p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Opinion addOpinion(String instId, String stepId, String content, String userId,
                               String userName, String opinionType, String attachments) {
        return addOpinion(instId, stepId, content, userId, userName, opinionType, attachments, null);
    }

    /**
     * 保存意见并按需触发「业务首次提交意见时」附加操作。
     *
     * @param saveType {@code submit}=用户主动提交意见；{@code draft}=暂存；null=其它历史调用（不触发）
     */
    @Transactional(rollbackFor = Exception.class)
    public Opinion addOpinion(String instId, String stepId, String content, String userId,
                               String userName, String opinionType, String attachments, String saveType) {
        log.info("Add approval opinion: instId={}, stepId={}, userId={}, hasAttachment={}",
                instId, stepId, userId, attachments != null && !attachments.isBlank());

        // 已结束的实例不允许再写意见。
        // 产品要求「结束后唯一能更新的是流程日志」——意见属于业务事实，
        // 事后被人改写会让已办结流程失去可信度。
        accessGuard.assertWritable(instId);

        // 双层兜底。即便 controller 已尝试 LoginHelper，
        // 在异步线程/SaToken context 失效场景下 userId/userName 仍可能为 null。
        // 这里再次尝试一次。
        // getUserId()/getUsername() 走 token extra（可能为空），
        // 必须从 getLoginUser() 反射读 LoginUser 字段（Redis 缓存路径，一定有数据）。
        try {
            Object lu = org.flowengine.common.satoken.utils.LoginHelper.getLoginUser();
            if (lu != null) {
                try {
                    java.lang.reflect.Method mGetUserId = lu.getClass().getMethod("getUserId");
                    java.lang.reflect.Method mGetUsername = lu.getClass().getMethod("getUsername");
                    java.lang.reflect.Method mGetNickname = lu.getClass().getMethod("getNickname");
                    if (userId == null || userId.isBlank()) {
                        Object v = mGetUserId.invoke(lu);
                        if (v != null) {
                            userId = String.valueOf(v);
                        }
                    }
                    if (userName == null || userName.isBlank()) {
                        Object v = mGetNickname.invoke(lu);
                        if (v != null && !String.valueOf(v).isBlank() && !"null".equals(String.valueOf(v))) {
                            userName = String.valueOf(v);
                        } else {
                            v = mGetUsername.invoke(lu);
                            if (v != null && !String.valueOf(v).isBlank() && !"null".equals(String.valueOf(v))) {
                                userName = String.valueOf(v);
                            }
                        }
                    }
                } catch (Exception ignore) {
                }
            }
        } catch (Exception ignore) {
        }
        if (userId == null || userId.isBlank()) {
            try {
                Object v = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
                if (v != null) {
                    userId = String.valueOf(v);
                }
            } catch (Exception ignore) {
            }
        }
        if (userName == null || userName.isBlank()) {
            try {
                String v = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
                if (v != null && !v.isBlank()) {
                    userName = v;
                } else {
                    v = org.flowengine.common.satoken.utils.LoginHelper.getNickName();
                    if (v != null && !v.isBlank()) {
                        userName = v;
                    }
                }
            } catch (Exception ignore) {
            }
        }

        // 彻底拿到 userName。
        // 业务要求：意见必须显示真实提交人，不允许"未知用户"等占位。
        // LoginHelper 拿不到 username 时（典型场景：token 只存了 userId 没存 username），
        // 1) 尝试从 getNickName() 拿
        // 2) 还拿不到 → 根据 userId 查 sys_user 表的 nick_name/user_name
        // 3) 还拿不到 → 抛业务异常,前端必须让用户重新登录
        if (userName == null || userName.isBlank()) {
            try {
                String nick = org.flowengine.common.satoken.utils.LoginHelper.getNickName();
                if (nick != null && !nick.isBlank()) {
                    userName = nick;
                    log.info("[addOpinion] userName 从 LoginHelper.getNickName() 兜底: userId={}", userId);
                }
            } catch (Exception ignore) {
            }
        }
        if ((userName == null || userName.isBlank()) && userId != null && !userId.isBlank()) {
            try {
                userName = lookupUserNameById(userId);
                if (userName != null && !userName.isBlank()) {
                    log.info("[addOpinion] userName 从 sys_user 兜底: userId={}, userName={}", userId, userName);
                }
            } catch (Exception e) {
                log.warn("[addOpinion] sys_user 查询失败: userId={}, err={}", userId, e.getMessage());
            }
        }
        if (userName == null || userName.isBlank()) {
            // 业务要求强制真实用户，禁止占位。抛业务异常让前端提示重新登录。
            throw new WorkflowBusinessException(
                "无法获取当前登录用户信息,请重新登录后再提交意见(userId=" + userId + ")");
        }
        if (userId == null || userId.isBlank()) {
            // login_name NOT NULL,这里直接用 userName 兜底(业务上 userName 一定能拿到时,userId 至少能记下个标识)
            userId = userName;
            log.warn("[addOpinion] userId 缺失,使用 userName 兜底: userName={}", userName);
        }

        // 记录最终落库的 userId/userName，便于排查前端没传 + LoginHelper 也拿不到的情况。
        log.info("[addOpinion-diag] final userId={}, userName={}, opinionType={}", userId, userName, opinionType);

        Opinion opinion = new Opinion();
        opinion.setOpinionId(UUID.randomUUID().toString());
        opinion.setInstId(instId);
        opinion.setStepId(stepId);
        opinion.setContent(content);
        opinion.setLoginName(userId);  // user_id 列不存在，存到 login_name 列
        opinion.setUserName(userName);
        opinion.setOpinionTypeStr(opinionType);
        opinion.setApprovalResultStr(opinionType);
        if (attachments != null && !attachments.isBlank()) {
            opinion.setAttachments(attachments);
        }
        // fe_wf_opinion 表的多列 NOT NULL 约束，PO 必须显式赋值（不能用数据库 default）。
        // 之前漏设 department/startTime/progress/efficiency/forceStatus 导致 DataIntegrityViolationException。
        LocalDateTime now = LocalDateTime.now();
        opinion.setDepartment("");  // 业务上暂未维护部门
        opinion.setStartTime(now);
        opinion.setPostTime(now);
        opinion.setCreateTime(now);
        opinion.setProgress("");
        opinion.setEfficiency(0);
        opinion.setForceStatus(0);
        opinion.setDelFlag(0);
        opinion.setType("host");  // 数据库 type 列 default 'host'，保持一致
        // 必须显式写租户号。
        // fe_wf_opinion 的 tenant_id 列可空，insertOpinion 是自定义 INSERT（已包含 tenant_id 列），
        // 多租户拦截器的 ignoreInsert 见到列已存在就直接跳过，不会补值 —— 之前这里没赋值，
        // 库里落的是 NULL；而查询时拦截器会自动追加 tenant_id = 当前租户，NULL 永远匹配不上，
        // 表现就是「提交意见成功，详情页却一条意见都看不到」。
        // TenantHelper 返回 String，而 Opinion.tenantId / fe_wf_opinion.tenant_id 是数值列（Long），
        // 必须显式转换，否则编译报「String 无法转换为 Long」。默认租户号取自 tenant.default-tenant-id（默认 000000，数值可解析）。
        opinion.setTenantId(cn.hutool.core.convert.Convert.toLong(
            org.flowengine.common.tenant.helper.TenantHelper.getTenantIdOrDefault()));

        Opinion saved = opinionRepository.save(opinion);
        log.info("Approval opinion added successfully: opinionId={}", saved.getOpinionId());
        // 只有「提交意见」动作才可能触发；暂存、附件保存、任务提交链路均不触发。
        if ("submit".equalsIgnoreCase(saveType)
                && !"attachment".equalsIgnoreCase(opinionType)
                && !"comment".equalsIgnoreCase(opinionType)) {
            triggerFirstSubmitOpinion(saved);
        }
        return saved;
    }

    /**
     * 首次判定：插入后取该人在本实例+步骤的最早一条意见，只有本次写入的那条才触发。
     * 这样并发提交时也只会有一个请求触发附加操作。
     */
    private void triggerFirstSubmitOpinion(Opinion saved) {
        try {
            Long currentId = saved.getId();
            if (currentId == null) {
                Opinion reloaded = opinionRepository.findByOpinionId(saved.getOpinionId());
                currentId = reloaded != null ? reloaded.getId() : null;
            }
            if (currentId == null) {
                return;
            }
            Long firstId = opinionRepository.findFirstIdByInstIdAndStepIdAndLoginName(
                    saved.getInstId(), saved.getStepId(), saved.getLoginName());
            if (firstId == null || !firstId.equals(currentId)) {
                return;
            }
            submitPostProcessService.triggerAppendFun(
                    saved.getInstId(), saved.getStepId(),
                    SubmitPostProcessService.APPEND_FUN_FIRST_SUBMIT_OPINION,
                    null, saved.getLoginName());
        } catch (Exception e) {
            log.warn("[首次提交意见] 触发附加操作失败: instId={}, stepId={}, err={}",
                    saved.getInstId(), saved.getStepId(), e.getMessage());
        }
    }

    /**
     * Update approval opinion
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateOpinion(String opinionId, String content, String userId) {
        log.info("Update approval opinion: opinionId={}, userId={}", opinionId, userId);
        
        Opinion opinion = opinionRepository.findByOpinionId(opinionId);
        if (opinion == null) {
            log.warn("Approval opinion not found: opinionId={}", opinionId);
            return false;
        }

        // Check if user is the opinion owner (use loginName since userId is non-persistent)
        // userId 可能为 null（异步任务或前端未传），用 Objects.equals 兜底
        if (!java.util.Objects.equals(userId, opinion.getLoginName())) {
            log.warn("No permission to modify others opinion: opinionId={}, userId={}, ownerLoginName={}",
                     opinionId, userId, opinion.getLoginName());
            return false;
        }

        opinion.setContent(content);
        opinion.setPostTime(LocalDateTime.now());
        opinionRepository.update(opinion);

        // 写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    opinion.getInstId(), opinion.getStepId(), null,
                    "UPDATE_OPINION",
                    userId, opinion.getUserName(),
                    "修改意见：" + (content != null && content.length() > 20 ? content.substring(0, 20) + "..." : content),
                    content, null, null, null);
        } catch (Exception logErr) {
            log.warn("[意见] 操作日志写入失败（不影响更新）: opinionId={}, err={}", opinionId, logErr.getMessage());
        }

        log.info("Approval opinion updated successfully: opinionId={}", opinionId);
        return true;
    }

    /**
     * 更新意见审批结果（1=同意 / 2=不同意）。
     * 用于 addOpinion 接口把前端勾选的 checkbox 状态持久化。
     * 返回更新后的 Opinion（重新从库读出），供 controller 直接转 VO 返回，避免
     * VO 还带旧 approvalResult 的脏数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public Opinion updateOpinionApprovalResult(String opinionId, Integer approvalResult) {
        if (opinionId == null || opinionId.isBlank()) return null;
        if (approvalResult == null || (approvalResult != 1 && approvalResult != 2)) return null;
        Opinion opinion = opinionRepository.findByOpinionId(opinionId);
        if (opinion == null) return null;
        opinion.setApprovalResult(approvalResult);
        opinionRepository.update(opinion);
        log.info("Opinion approvalResult updated: opinionId={}, approvalResult={}", opinionId, approvalResult);
        return opinionRepository.findByOpinionId(opinionId);
    }

    /**
     * Delete approval opinion (soft delete)
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteOpinion(String opinionId, String userId) {
        log.info("Delete approval opinion: opinionId={}, userId={}", opinionId, userId);
        
        Opinion opinion = opinionRepository.findByOpinionId(opinionId);
        if (opinion == null) {
            log.warn("Approval opinion not found: opinionId={}", opinionId);
            return false;
        }

        // Check if user is the opinion owner (use loginName since userId is non-persistent)
        // userId 可能为 null（异步任务或前端未传），用 Objects.equals 兜底
        if (!java.util.Objects.equals(userId, opinion.getLoginName())) {
            log.warn("No permission to delete others opinion: opinionId={}, userId={}, ownerLoginName={}",
                     opinionId, userId, opinion.getLoginName());
            return false;
        }

        // 删除意见同样受结束冻结约束。
        // 放在存在性与权限校验之后：实例已结束时，无论是不是本人都不该改得动。
        accessGuard.assertWritable(opinion.getInstId());

        opinion.setDelFlag(1);
        opinionRepository.update(opinion);

        // 写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    opinion.getInstId(), opinion.getStepId(), null,
                    "DELETE_OPINION",
                    userId, opinion.getUserName(),
                    "删除意见：" + (opinion.getContent() != null && opinion.getContent().length() > 20
                            ? opinion.getContent().substring(0, 20) + "..." : opinion.getContent()),
                    opinion.getContent(), null, null, null);
        } catch (Exception logErr) {
            log.warn("[意见] 操作日志写入失败（不影响删除）: opinionId={}, err={}", opinionId, logErr.getMessage());
        }

        log.info("Approval opinion deleted successfully: opinionId={}", opinionId);
        return true;
    }

    /**
     * Get all opinions of an instance
     */
    public List<Opinion> getOpinionsByInstId(String instId) {
        // D3 按步骤协同工作配置过滤/脱敏经办人间的会签意见
        return collaborationGateService.applyOpinionVisibility(instId, opinionRepository.findByInstId(instId));
    }

    /**
     * 根据 userId 兜底查 sys_user 表的真实姓名。
     * 用于 LoginHelper.getUsername() 返回 null 时补救（业务要求意见必须显示真实用户）。
     * 用户ID 形态可能是 "345345345"（纯数字）或 "sys_user:1"（SaToken loginId）。
     * 优先查 user_id 列（数字），也尝试 user_name 列（loginName 形态）。
     *
     * 5b：两次查询与形态解析已下移到 {@link SysUserProfileGateway#findNickName}，
     * 本方法只保留调用与空值语义。
     */
    private String lookupUserNameById(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        return sysUserProfileGateway.findNickName(userId);
    }

    /**
     * Get opinions of a step
     *
     * @deprecated ：step_id 是 BPMN 节点 key，所有实例共用，
     * 单独按 stepId 查会把别的流程实例的意见一并返回（实测 {@code Activity_1oolcaf}
     * 已经出现在跨实例的返回里）。新代码请改用
     * {@link #getOpinionsByInstIdAndStepId(String, String)}。
     * 保留此方法仅为兼容尚未迁移的旧调用方。
     */
    @Deprecated
    public List<Opinion> getOpinionsByStepId(String stepId) {
        return opinionRepository.findByStepId(stepId);
    }

    /**
     * 按「实例 + 步骤」查询意见（跨实例隔离后的正确取数口径）。
     *
     * <p>：产品要求「意见列表按生效步骤隔离加载」。
     * {@code fe_wf_opinion.step_id} 存的是 BPMN 节点 ID 而非实例步骤 ID，
     * 它在所有实例里都相同，只用它做查询必然串数据。</p>
     *
     * @param instId 流程实例 ID
     * @param stepId 步骤 ID（BPMN 节点 ID）
     * @return 该实例该步骤下的意见，按创建时间倒序
     */
    public List<Opinion> getOpinionsByInstIdAndStepId(String instId, String stepId) {
        // D3 按步骤协同工作配置过滤/脱敏经办人间的会签意见
        return collaborationGateService.applyOpinionVisibility(instId, opinionRepository.findByInstIdAndStepId(instId, stepId));
    }

    /**
     * Get opinion detail
     */
    public Opinion getOpinionById(Long id) {
        return opinionRepository.findById(id);
    }

    /**
     * Update opinion score
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateOpinionScore(String opinionId, Integer score, String scoreUserId) {
        log.info("Update opinion score: opinionId={}, score={}, scoreUserId={}", opinionId, score, scoreUserId);

        // Check score range
        if (score == null || score < 1 || score > 5) {
            throw new IllegalArgumentException("Score must be between 1 and 5");
        }

        // Check if opinion exists
        Opinion opinion = opinionRepository.findByOpinionId(opinionId);
        if (opinion == null) {
            throw new IllegalArgumentException("Opinion not found: " + opinionId);
        }

        // Update score
        int updated = opinionRepository.updateScore(opinionId, score, scoreUserId);
        if (updated == 0) {
            throw new WorkflowBusinessException("Failed to update score");
        }

        log.info("Opinion score updated successfully: opinionId={}, score={}", opinionId, score);
    }
}
