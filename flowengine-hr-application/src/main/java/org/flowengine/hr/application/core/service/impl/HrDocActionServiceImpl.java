package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.service.HrDocActionService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.repository.HrOffboardingRepository;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrRegularizationRepository;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

/**
 * 单据状态标记服务实现（B0 直接生效路径；前端 demo/logic.ts TRANSITIONS / doc-actions.ts 同口径）。
 * 20261117-chenweihua：非法迁移先拒绝零写入；approve/reject 服务端写审批人/时间/意见（防伪造）；
 * 状态变更写 hr_change_log（entity=doc field=status，前端 applyDocAction 留痕同口径）。
 * effect 不在此入口 —— 生效联动走各 EffectService（事务内联动主数据）。
 * 乐观锁：先读后改 + 仓储显式 revision，冲突整体回滚。
 *
 * <p>审批预留（需求 §9，Flowable 挂点）：审批接入后 approve/reject 由流程回调驱动，
 * 本服务退化为回调落状态；B0 为 HR 手动确认（hr:core:approve 权限点，Controller 复核）。
 */
@Service("hrDocActionService")
@RequiredArgsConstructor
public class HrDocActionServiceImpl implements HrDocActionService {

    private final HrOnboardingRepository onboardingRepository;
    private final HrRegularizationRepository regularizationRepository;
    private final HrTransferRepository transferRepository;
    private final HrOffboardingRepository offboardingRepository;
    private final HrChangeLogService changeLogService;

    /** 状态机（前端 TRANSITIONS 逐字同口径；effect 由各生效服务承载，不在此表） */
    private static final Map<String, Map<String, String>> TRANSITIONS = Map.of(
            "draft", Map.of("submit", "pending", "cancel", "cancelled"),
            "pending", Map.of("approve", "approved", "reject", "rejected", "cancel", "cancelled"),
            "approved", Map.of("cancel", "cancelled"),
            "rejected", Map.of("resubmit", "draft", "cancel", "cancelled"),
            "cancelled", Map.of(),
            "effected", Map.of());

    private static final Set<String> ACTIONS = Set.of("submit", "approve", "reject", "cancel", "resubmit");
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void apply(String docType, Long id, String action, String comment) {
        if (id == null) {
            throw new ServiceException("单据 id 不能为空");
        }
        if (action == null || "effect".equals(action)) {
            throw new ServiceException("生效请调用单据生效端点");
        }
        if (!ACTIONS.contains(action)) {
            throw new ServiceException("未知单据操作：" + action);
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        boolean isApproval = "approve".equals(action) || "reject".equals(action);
        switch (docType == null ? "" : docType) {
            case "onboarding" -> {
                HrOnboarding doc = onboardingRepository.selectById(id);
                requireExists(doc, "入职单");
                String before = doc.getApprovalStatus();
                doc.setApprovalStatus(transition(before, action));
                if (isApproval) {
                    doc.setApprovedBy(HrAudit.nickName());
                    doc.setApprovedTime(now);
                    doc.setApprovalComment(comment);
                }
                doc.setUpdateBy(operator);
                doc.setUpdateTime(now);
                requireSaved(onboardingRepository.updateById(doc));
                logStatus(id, before, doc.getApprovalStatus(), comment);
            }
            case "regularization" -> {
                HrRegularization doc = regularizationRepository.selectById(id);
                requireExists(doc, "转正单");
                String before = doc.getApprovalStatus();
                doc.setApprovalStatus(transition(before, action));
                if (isApproval) {
                    doc.setApprovedBy(HrAudit.nickName());
                    doc.setApprovedTime(now);
                    doc.setApprovalComment(comment);
                }
                doc.setUpdateBy(operator);
                doc.setUpdateTime(now);
                requireSaved(regularizationRepository.updateById(doc));
                logStatus(id, before, doc.getApprovalStatus(), comment);
            }
            case "transfer" -> {
                HrTransfer doc = transferRepository.selectById(id);
                requireExists(doc, "异动单");
                String before = doc.getApprovalStatus();
                doc.setApprovalStatus(transition(before, action));
                if (isApproval) {
                    doc.setApprovedBy(HrAudit.nickName());
                    doc.setApprovedTime(now);
                    doc.setApprovalComment(comment);
                }
                doc.setUpdateBy(operator);
                doc.setUpdateTime(now);
                requireSaved(transferRepository.updateById(doc));
                logStatus(id, before, doc.getApprovalStatus(), comment);
            }
            case "offboarding" -> {
                HrOffboarding doc = offboardingRepository.selectById(id);
                requireExists(doc, "离职单");
                String before = doc.getApprovalStatus();
                doc.setApprovalStatus(transition(before, action));
                if (isApproval) {
                    doc.setApprovedBy(HrAudit.nickName());
                    doc.setApprovedTime(now);
                    doc.setApprovalComment(comment);
                }
                doc.setUpdateBy(operator);
                doc.setUpdateTime(now);
                requireSaved(offboardingRepository.updateById(doc));
                logStatus(id, before, doc.getApprovalStatus(), comment);
            }
            default -> throw new ServiceException("未知单据类型：" + docType);
        }
    }

    private void requireExists(Object doc, String label) {
        if (doc == null) {
            throw new ServiceException(label + "不存在或已删除");
        }
    }

    /** 非法迁移先抛错，不改任何状态（前端 docTransition 同口径） */
    private String transition(String status, String action) {
        String next = TRANSITIONS.getOrDefault(status, Map.of()).get(action);
        if (next == null) {
            throw new ServiceException("单据状态 " + status + " 不允许操作 " + action);
        }
        return next;
    }

    private void requireSaved(int rows) {
        if (rows == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /** 状态留痕（前端 applyDocAction：entity=doc、entityName=单据 id、sourceDoc=审批意见） */
    private void logStatus(Long id, String before, String after, String comment) {
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("doc");
        log.setEntityId(id);
        log.setEntityName(String.valueOf(id));
        log.setField("status");
        log.setBefore(before);
        log.setAfter(after);
        log.setSourceDoc(comment);
        changeLogService.append(log);
    }
}