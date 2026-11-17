package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.service.AnnualSettleService;
import org.flowengine.hr.application.attendance.support.AttendanceRules;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 离职年假结算服务实现（前端 attendance-effects.ts L658-673 settleAnnualOnLeave 逐字口径，
 * 手动兜底路径 leave-balance.vue saveSettle L278-354 同语义）。
 * 20261117-chenweihua：单事务原子成对写 settle 流水 + quota 收敛（不经通用 CRUD，裁决红线）；
 * 幂等守卫=该账本已有 settle 流水即跳过（saveSettle 以 kind=settle 判重同口径）；
 * 在途冻结（frozen&gt;0）跳过——冻结是审批中预留，在途单据未决就关闭余额会让后续扣减落空，
 * 由余额页手动结算兜底（入口仅对离职员工开放）；已休超折算不倒扣（settleAnnual 钳 0，规则层承载）。
 * settle 流水 amount=折算应折薪天数（P2 薪酬消费）；留痕以 settle 流水承载，不追加变更台账（R49 口径）。
 */
@Service("annualSettleService")
@RequiredArgsConstructor
public class AnnualSettleServiceImpl implements AnnualSettleService {

    private final HrLeaveTypeRepository leaveTypeRepository;
    private final HrLeaveBalanceRepository leaveBalanceRepository;
    private final HrLeaveBalanceLogRepository leaveBalanceLogRepository;

    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final String KIND_SETTLE = "settle";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public double settleAnnualOnLeave(Long userId, String lastWorkDate, String sourceDoc) {
        // 前端 L659：日期非法返回 0（不抛错——离职生效主流程不被结算入参阻断）
        if (userId == null || lastWorkDate == null || !DATE.matcher(lastWorkDate).matches()) {
            return 0;
        }
        int year = Integer.parseInt(lastWorkDate.substring(0, 4));
        // 年假类型集合（前端 annualIds：annualQuota=true；类型量级远小于 500 上限）
        List<HrLeaveType> annualTypes = leaveTypeRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, null)
                .getRows().stream().filter(t -> Boolean.TRUE.equals(t.getAnnualQuota())).toList();
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        double total = 0;
        for (HrLeaveType type : annualTypes) {
            HrLeaveBalance balance = leaveBalanceRepository.selectByUserTypeYear(userId, type.getId(), year);
            if (balance == null) {
                continue;
            }
            // 在途冻结跳过（前端 L665）：先处理在途单据再手动结算
            if (nz(balance.getFrozen()) > 0) {
                continue;
            }
            // 幂等守卫（前端 L666）：已有 settle 流水即跳过，重复结算不叠加
            if (hasSettle(balance.getId())) {
                continue;
            }
            double days = AttendanceRules.settleAnnual(balance, lastWorkDate);
            // 成对写：settle 流水（折算天数，P2 折薪载体）+ quota 收敛为 used 关闭账本（剩余归零）
            appendLog(balance.getId(), days, sourceDoc, now, operator);
            balance.setQuota(balance.getUsed() == null ? BigDecimal.ZERO : balance.getUsed());
            balance.setUpdateBy(operator);
            balance.setUpdateTime(now);
            if (leaveBalanceRepository.updateById(balance) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            total += days;
        }
        return round2(total);
    }

    /** 该账本是否已有 settle 流水（kind=settle 至多一条，total 判存即够，不扫全量流水） */
    private boolean hasSettle(Long balanceId) {
        HrLeaveBalanceLog condition = new HrLeaveBalanceLog();
        condition.setBalanceId(balanceId);
        condition.setKind(KIND_SETTLE);
        return leaveBalanceLogRepository.selectPage(1, 1, condition).getTotal() > 0;
    }

    private void appendLog(Long balanceId, double amount, String sourceDoc, LocalDateTime now, String operator) {
        HrLeaveBalanceLog log = new HrLeaveBalanceLog();
        log.setBalanceId(balanceId);
        log.setKind(KIND_SETTLE);
        log.setAmount(BigDecimal.valueOf(round2(amount)));
        log.setLogTime(now);
        log.setSourceDoc(sourceDoc == null ? "" : sourceDoc);
        log.setCreateBy(operator);
        log.setCreateTime(now);
        leaveBalanceLogRepository.append(log);
    }

    private static double nz(BigDecimal v) {
        return v == null ? 0 : v.doubleValue();
    }

    private static double round2(double n) {
        return Math.round(n * 100) / 100.0;
    }
}
