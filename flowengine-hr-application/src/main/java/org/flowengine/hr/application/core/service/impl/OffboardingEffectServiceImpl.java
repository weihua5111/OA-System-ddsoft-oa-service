package org.flowengine.hr.application.core.service.impl;

import cn.hutool.core.lang.Dict;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.attendance.service.AnnualSettleService;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.service.OffboardingEffectService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrHandoverItem;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrHandoverItemRepository;
import org.flowengine.hr.domain.core.repository.HrOffboardingRepository;
import org.flowengine.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 离职生效联动服务实现（前端 hr-effects.ts effectOffboarding 同语义，单事务原子写入）。
 * 20261117-chenweihua：幂等短路最先 → 状态门 → 交接门禁先于一切写入（FR-CORE-19：任一项未完成
 * 整体拒绝，不产生半截离职数据）→ 员工存在。交接真源是 hr_offboarding.handover JSON 快照
 * （T4 起整块读写，hr_handover_item 子表当前无写路径）；子表若有行一并校验（防御口径）。
 * 停账号 updateUserStatus(id,"1")（system 停用口径）；active/expiring 合同逐份 terminated 并留痕；
 * leaveDate 兜底今天回填单据，leaveReason 以离职类型承载（前端 emp.leaveReason=doc.type 同口径）；
 * empStatus 由投影派生 left/retired（退休→retired，b0-t6 需求说明口径；前端演示恒 left，差异已对账注明）。
 *
 * <p>审批预留（需求 §9，Flowable 挂点）：审批接入后在此发起流程，审批回调驱动 effect；
 * B0 走「直接生效」路径，process_instance_id 恒空，不引 Flowable 依赖。
 *
 * <p>年假结算联动（20261117-chenweihua B1-T5 接线，前端 hr-effects.ts L214 settleAnnualOnLeave，
 * TC-ATT-12）：生效事务内调 AnnualSettleService —— 折算写 settle 流水 + quota 收敛关闭账本，
 * 在途冻结/已结算账本跳过（幂等），由余额页手动结算兜底。
 */
@Service("offboardingEffectService")
@RequiredArgsConstructor
public class OffboardingEffectServiceImpl implements OffboardingEffectService {

    private final HrOffboardingRepository offboardingRepository;
    private final HrHandoverItemRepository handoverItemRepository;
    private final HrContractRepository contractRepository;
    private final HrEmployeeProjectionRepository projectionRepository;
    private final HrChangeLogService changeLogService;
    private final ISysUserService sysUserService;
    /** 20261117-chenweihua B1-T5：离职年假结算联动（考勤域专用服务，同事务原子写） */
    private final AnnualSettleService annualSettleService;

    private static final String DOC_APPROVED = "approved";
    private static final String DOC_EFFECTED = "effected";
    private static final String STATUS_DISABLED = "1";
    private static final String STATUS_NORMAL = "0";
    private static final String CONTRACT_ACTIVE = "active";
    private static final String CONTRACT_EXPIRING = "expiring";
    private static final String CONTRACT_TERMINATED = "terminated";
    private static final String LEAVE_TYPE_RETIRED = "退休";
    private static final String EMP_LEFT = "left";
    private static final String EMP_RETIRED = "retired";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void effect(Long offboardingId) {
        if (offboardingId == null) {
            throw new ServiceException("离职单 id 不能为空");
        }
        HrOffboarding doc = offboardingRepository.selectById(offboardingId);
        if (doc == null) {
            throw new ServiceException("离职单不存在或已删除");
        }
        if (DOC_EFFECTED.equals(doc.getApprovalStatus())) {
            return;
        }
        if (!DOC_APPROVED.equals(doc.getApprovalStatus())) {
            throw new ServiceException("仅已审批通过的离职单可生效");
        }
        // 交接门禁先于一切写入（前端 undone 列表拼接提示同口径）
        checkHandoverGate(doc);
        Long userId = doc.getUserId();
        sysUserService.checkUserAllowed(userId);
        HrEmployeeView emp = projectionRepository.selectEmployeeByUserId(userId);
        if (emp == null) {
            throw new ServiceException("员工不存在");
        }
        LocalDate leaveDate = doc.getLastWorkDate() != null ? doc.getLastWorkDate() : LocalDate.now();
        String leaveReason = doc.getType();
        String targetStatus = LEAVE_TYPE_RETIRED.equals(leaveReason) ? EMP_RETIRED : EMP_LEFT;
        String sourceDoc = String.valueOf(doc.getId());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();

        // 留痕先写（R49 全字段回放：状态/账号/最后工作日/离职原因逐项前后值）
        appendLog("employee", userId, emp.getNickName(), "empStatus", emp.getEmpStatus(), targetStatus, sourceDoc);
        appendLog("employee", userId, emp.getNickName(), "accountActive",
                String.valueOf(STATUS_NORMAL.equals(emp.getStatus())), "false", sourceDoc);
        appendLog("employee", userId, emp.getNickName(), "leaveDate", str(emp.getLeaveDate()), str(leaveDate), sourceDoc);
        appendLog("employee", userId, emp.getNickName(), "leaveReason", str(emp.getLeaveReason()), str(leaveReason), sourceDoc);

        // 停账号（system 停用口径 status=1；updateUserStatus 不预热缓存，无幻影风险）
        if (sysUserService.updateUserStatus(userId, STATUS_DISABLED) == 0) {
            throw new ServiceException("离职生效失败：停用账号未成功");
        }
        // 合同终止：active/expiring 逐份 terminated + 留痕（前端 hdb.contracts.forEach 同口径）
        List<HrContract> contracts = contractRepository.selectByUserId(userId);
        for (HrContract contract : contracts) {
            if (!CONTRACT_ACTIVE.equals(contract.getContractStatus())
                    && !CONTRACT_EXPIRING.equals(contract.getContractStatus())) {
                continue;
            }
            appendLog("contract", contract.getId(), emp.getNickName() + "-" + contract.getType(),
                    "contractStatus", contract.getContractStatus(), CONTRACT_TERMINATED, sourceDoc);
            contract.setContractStatus(CONTRACT_TERMINATED);
            contract.setUpdateBy(operator);
            contract.setUpdateTime(now);
            if (contractRepository.updateById(contract) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        }

        // 回写离职单：effected + 最后工作日兜底回填（leaveReason 真源即 type 列，无需另写）
        doc.setApprovalStatus(DOC_EFFECTED);
        doc.setLastWorkDate(leaveDate);
        doc.setUpdateBy(operator);
        doc.setUpdateTime(now);
        if (offboardingRepository.updateById(doc) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 年假结算联动（20261117-chenweihua B1-T5 接线，前端 hr-effects.ts L214 同口径）：lastWorkDate
        // 取离职单（兜底今天后的 leaveDate），sourceDoc 溯源本单；折算天数写 settle 流水供 P2 折薪，
        // 在途冻结/已结算账本跳过；结算失败（乐观锁冲突）整体回滚，重试幂等
        annualSettleService.settleAnnualOnLeave(userId, leaveDate.toString(), sourceDoc);
    }

    /** 交接门禁：handover JSON 快照全部 done；hr_handover_item 子表若有行一并校验 */
    private void checkHandoverGate(HrOffboarding doc) {
        StringBuilder undone = new StringBuilder();
        if (StringUtils.isNotBlank(doc.getHandover())) {
            List<Dict> items;
            try {
                items = JsonUtils.parseArrayMap(doc.getHandover());
            } catch (Exception e) {
                throw new ServiceException("交接清单格式非法，应为 JSON 数组");
            }
            if (items != null) {
                for (Dict item : items) {
                    if (!Boolean.TRUE.equals(item.getBool("done"))) {
                        if (!undone.isEmpty()) {
                            undone.append("、");
                        }
                        undone.append(Objects.toString(item.getStr("item"), ""));
                    }
                }
            }
        }
        for (HrHandoverItem item : handoverItemRepository.selectByOffboardingId(doc.getId())) {
            if (!Boolean.TRUE.equals(item.getDone())) {
                if (!undone.isEmpty()) {
                    undone.append("、");
                }
                undone.append(Objects.toString(item.getItem(), ""));
            }
        }
        if (!undone.isEmpty()) {
            throw new ServiceException("交接未完成：" + undone);
        }
    }

    private void appendLog(String entity, Long entityId, String entityName, String field,
                           String before, String after, String sourceDoc) {
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity(entity);
        log.setEntityId(entityId);
        log.setEntityName(entityName);
        log.setField(field);
        log.setBefore(before);
        log.setAfter(after);
        log.setSourceDoc(sourceDoc);
        changeLogService.append(log);
    }

    private String str(Object value) {
        return Objects.toString(value, "");
    }
}
