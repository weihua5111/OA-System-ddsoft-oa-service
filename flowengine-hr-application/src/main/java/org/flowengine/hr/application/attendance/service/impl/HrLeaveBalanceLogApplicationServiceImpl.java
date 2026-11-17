package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceLogCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveBalanceLogQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveBalanceLogApplicationService;
import org.flowengine.hr.application.attendance.support.AttendanceRules;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 假期余额账本应用服务实现（只增不改不删，照 B0 HrHeadcountLogApplicationServiceImpl 口径）。
 * 20261117-chenweihua：仓储端口无 update/delete，本服务只建 create+page；
 * kind 白名单 grant/deduct/freeze/unfreeze/settle（前端 attendance.ts kind union）；
 * amount 恒正数（方向由 kind 表达，schema COMMENT 口径）；契约 time 映射 logTime 列，缺省当前时刻；
 * 操作人服务端取登录人（create_by，防伪造）。
 *
 * <p>20261117-chenweihua（B1-T3 修复轮 R1）：直增流水不参与余额闭环——本服务只 append 账本、不动余额，
 * 余额+流水成对写责任归调用方（前端 leave-balance.vue 客户端编排 / T5 专用端点原子写）；
 * amount 统一 setScale(2, HALF_UP)（Minor-3，与余额服务 quota/used/frozen 两位小数口径一致）。
 */
@Service("hrLeaveBalanceLogApplicationService")
@RequiredArgsConstructor
public class HrLeaveBalanceLogApplicationServiceImpl implements HrLeaveBalanceLogApplicationService {

    private final HrLeaveBalanceLogRepository leaveBalanceLogRepository;
    private final HrLeaveBalanceRepository leaveBalanceRepository;

    private static final String FLAG_OFF = "0";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 20261117-chenweihua：账目类型五值白名单（与前端 attendance.ts HrLeaveBalanceLog.kind union 同口径） */
    private static final List<String> LOG_KINDS = List.of("grant", "deduct", "freeze", "unfreeze", "settle");

    @Override
    public PageResult<HrLeaveBalanceLog> page(int pageNum, int pageSize, HrLeaveBalanceLogQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrLeaveBalanceLog condition = new HrLeaveBalanceLog();
        if (query != null) {
            condition.setBalanceId(query.getBalanceId());
            condition.setKind(query.getKind());
            condition.setSourceDoc(query.getSourceDoc());
        }
        return leaveBalanceLogRepository.selectPage(num, size, condition);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrLeaveBalanceLogCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("账本流水信息不能为空");
        }
        if (cmd.getBalanceId() == null) {
            throw new ServiceException("请选择所属余额");
        }
        if (leaveBalanceRepository.selectById(cmd.getBalanceId()) == null) {
            throw new ServiceException("假期余额不存在或已删除");
        }
        if (StringUtils.isBlank(cmd.getKind()) || !LOG_KINDS.contains(cmd.getKind())) {
            throw new ServiceException("账目类型非法，应为 grant/deduct/freeze/unfreeze/settle");
        }
        // 20261117-chenweihua B1-T6 Nit-B：先 setScale 再判正——0.001 这类亚分位入参若先判正后舍入，
        // 会以 0.00 落库破坏「amount 恒正」不变量（方向由 kind 表达，0 额流水无意义）
        BigDecimal amount = cmd.getAmount() == null ? null : cmd.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("发生额必须大于 0（方向由账目类型表达）");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime logTime = now;
        if (StringUtils.isNotBlank(cmd.getTime())) {
            String normalized = AttendanceRules.normalizeDatetime(cmd.getTime());
            if (normalized.isEmpty()) {
                throw new ServiceException("发生时刻须为 YYYY-MM-DD HH:mm 格式");
            }
            logTime = LocalDateTime.parse(normalized, DATETIME);
        }
        String operator = HrAudit.userIdStr();
        HrLeaveBalanceLog entity = new HrLeaveBalanceLog();
        entity.setBalanceId(cmd.getBalanceId());
        entity.setKind(cmd.getKind());
        entity.setAmount(amount);
        entity.setLogTime(logTime);
        entity.setSourceDoc(cmd.getSourceDoc());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return leaveBalanceLogRepository.append(entity);
    }
}
