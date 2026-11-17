package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveBalanceQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveBalanceApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期余额应用服务实现。
 * 20261117-chenweihua：员工×类型×年度唯一（DB 部分唯一索引 uk_hr_leave_balance 兜底，服务层前置查重
 * 中文提示——前端 leave-balance.vue saveGrant「该员工该年度已发放此假期类型，禁止重复发放」同口径，TC-ATT-11）。
 * 调整留痕纪律（简报）：quota/used/frozen 任一变动必 append leaveBalanceLog，前后值/原因/操作人落 remark
 * （账本 DTO 无 before/after 列，remark 承载）；余额 update 与流水 append 同一事务（rollbackFor），
 * 乐观锁冲突零写入。freeze/unfreeze 写路径 T5 建，本任务调整端点留痕即可。
 *
 * <p>kind 映射裁决（前端无通用调整端点，仅 grant 发放/settle 结算两手工路径；账本 kind 词汇冻结五值）：
 * quota 增 → grant、quota 减 → settle（额度收敛，前端 settle quota=used 同向）；
 * used 增 → deduct、used 减 → settle（已用冲减，remark 注明；不记 deduct 防「deduct 合计=used」对账被污染）；
 * frozen 增 → freeze、frozen 减 → unfreeze（方向由 kind 表达，schema COMMENT 口径）。
 * amount 恒正数=差额绝对值（两位小数）。此映射为 T3 实现裁决，已在交付报告标注供审查。
 */
@Service("hrLeaveBalanceApplicationService")
@RequiredArgsConstructor
public class HrLeaveBalanceApplicationServiceImpl implements HrLeaveBalanceApplicationService {

    private final HrLeaveBalanceRepository leaveBalanceRepository;
    private final HrLeaveBalanceLogRepository leaveBalanceLogRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "假期余额不存在或已删除";
    private static final String DUPLICATE_MSG = "该员工该年度已发放此假期类型，禁止重复发放";

    @Override
    public PageResult<HrLeaveBalance> page(int pageNum, int pageSize, HrLeaveBalanceQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrLeaveBalance condition = new HrLeaveBalance();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setLeaveTypeId(query.getLeaveTypeId());
            condition.setYear(query.getYear());
        }
        return leaveBalanceRepository.selectPage(num, size, condition);
    }

    @Override
    public HrLeaveBalance detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrLeaveBalanceCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("假期余额信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        if (cmd.getLeaveTypeId() == null) {
            throw new ServiceException("请选择假期类型");
        }
        if (cmd.getYear() == null) {
            throw new ServiceException("请填写额度年度");
        }
        // 年度有效范围（前端 saveGrant 1970~2100 同口径）
        if (cmd.getYear() < 1970 || cmd.getYear() > 2100) {
            throw new ServiceException("年度须为有效年份");
        }
        if (leaveBalanceRepository.selectByUserTypeYear(cmd.getUserId(), cmd.getLeaveTypeId(), cmd.getYear()) != null) {
            throw new ServiceException(DUPLICATE_MSG);
        }
        BigDecimal quota = nonNegative(cmd.getQuota(), "年度额度");
        BigDecimal used = nonNegative(cmd.getUsed(), "已使用");
        BigDecimal frozen = nonNegative(cmd.getFrozen(), "冻结");
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrLeaveBalance entity = new HrLeaveBalance();
        entity.setUserId(cmd.getUserId());
        entity.setLeaveTypeId(cmd.getLeaveTypeId());
        entity.setYear(cmd.getYear());
        entity.setQuota(quota);
        entity.setUsed(used);
        entity.setFrozen(frozen);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        Long id = leaveBalanceRepository.insert(entity);
        // 发放留痕（前端 saveGrant 写 grant 流水同口径）：初始额度>0 记 grant；初始 used/frozen 属历史结转，
        // 非零同样留痕（调整必留痕纪律覆盖创建态非零值）
        if (quota.compareTo(BigDecimal.ZERO) > 0) {
            appendLog(id, "grant", quota, "发放", BigDecimal.ZERO, quota, cmd.getReason(), now, operator);
        }
        if (used.compareTo(BigDecimal.ZERO) > 0) {
            appendLog(id, "deduct", used, "已使用（历史结转）", BigDecimal.ZERO, used, cmd.getReason(), now, operator);
        }
        if (frozen.compareTo(BigDecimal.ZERO) > 0) {
            appendLog(id, "freeze", frozen, "冻结（历史结转）", BigDecimal.ZERO, frozen, cmd.getReason(), now, operator);
        }
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrLeaveBalanceCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("假期余额 id 不能为空");
        }
        HrLeaveBalance exist = requireExists(cmd.getId());
        if (cmd.getRevision() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 先读后改：不碰 userId/leaveTypeId/year（账本归属三元组不可迁移，照 B0 userId 防护）
        BigDecimal beforeQuota = exist.getQuota();
        BigDecimal beforeUsed = exist.getUsed();
        BigDecimal beforeFrozen = exist.getFrozen();
        if (cmd.getQuota() != null) {
            exist.setQuota(nonNegative(cmd.getQuota(), "年度额度"));
        }
        if (cmd.getUsed() != null) {
            exist.setUsed(nonNegative(cmd.getUsed(), "已使用"));
        }
        if (cmd.getFrozen() != null) {
            exist.setFrozen(nonNegative(cmd.getFrozen(), "冻结"));
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        exist.setRevision(cmd.getRevision());
        String operator = HrAudit.userIdStr();
        exist.setUpdateBy(operator);
        LocalDateTime now = LocalDateTime.now();
        exist.setUpdateTime(now);
        if (leaveBalanceRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 调整必留痕：逐字段差额 append 账本（同一事务，冲突时上面已抛异常零写入）
        appendDelta(exist.getId(), "额度", beforeQuota, exist.getQuota(), cmd.getReason(), now, operator);
        appendDelta(exist.getId(), "已用", beforeUsed, exist.getUsed(), cmd.getReason(), now, operator);
        appendDelta(exist.getId(), "冻结", beforeFrozen, exist.getFrozen(), cmd.getReason(), now, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的假期余额");
        }
        leaveBalanceRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrLeaveBalance requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("假期余额 id 不能为空");
        }
        HrLeaveBalance exist = leaveBalanceRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 天数字段缺省 0（DB DEFAULT 0），负数拒绝（余额/已用/冻结无负值语义） */
    private BigDecimal nonNegative(BigDecimal value, String label) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 逐字段差额留痕：无变动不记；kind 映射见类注释裁决
     * （额度增 grant/减 settle；已用增 deduct/减 settle 冲减；冻结增 freeze/减 unfreeze）。
     */
    private void appendDelta(Long balanceId, String field, BigDecimal before, BigDecimal after,
                             String reason, LocalDateTime now, String operator) {
        int cmp = after.compareTo(before);
        if (cmp == 0) {
            return;
        }
        BigDecimal amount = after.subtract(before).abs().setScale(2, RoundingMode.HALF_UP);
        String kind;
        String label;
        switch (field) {
            case "额度" -> {
                kind = cmp > 0 ? "grant" : "settle";
                label = cmp > 0 ? "额度调整" : "额度收敛";
            }
            case "已用" -> {
                kind = cmp > 0 ? "deduct" : "settle";
                label = cmp > 0 ? "已用调整" : "已用冲减";
            }
            default -> {
                kind = cmp > 0 ? "freeze" : "unfreeze";
                label = cmp > 0 ? "冻结调整" : "解冻调整";
            }
        }
        appendLog(balanceId, kind, amount, label, before, after, reason, now, operator);
    }

    /** 账本追加：前后值/原因/操作人落 remark（账本 DTO 无 before/after 列，简报留痕纪律） */
    private void appendLog(Long balanceId, String kind, BigDecimal amount, String label,
                           BigDecimal before, BigDecimal after, String reason, LocalDateTime now, String operator) {
        HrLeaveBalanceLog log = new HrLeaveBalanceLog();
        log.setBalanceId(balanceId);
        log.setKind(kind);
        log.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        log.setLogTime(now);
        log.setSourceDoc("");
        String reasonText = reason == null || reason.isBlank() ? "未填写" : reason.trim();
        log.setRemark(label + "：" + before.stripTrailingZeros().toPlainString() + "→"
                + after.stripTrailingZeros().toPlainString() + " 天；原因：" + reasonText
                + "；操作人：" + HrAudit.nickName());
        log.setDelFlag(FLAG_OFF);
        log.setRevision(0);
        log.setCreateBy(operator);
        log.setCreateTime(now);
        log.setUpdateBy(operator);
        log.setUpdateTime(now);
        leaveBalanceLogRepository.append(log);
    }
}