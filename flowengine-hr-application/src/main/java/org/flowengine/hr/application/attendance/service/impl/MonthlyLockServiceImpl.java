package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.service.MonthlyLockService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 月报锁定服务实现（前端 attendance-effects.ts L593-652 lockMonthly/unlockMonthly 同语义）。
 * 20261117-chenweihua：幂等短路（已锁定/未锁定直接返回）；lockedBy 取登录账号（实体列注释口径，
 * 前端演示态恒 'HR'，后端落真实账号）；解锁清空 lockedBy/lockedTime（前端置 '' 同口径，timestamp 落 null）。
 * 锁定门禁不在本服务——日汇总重算/月报刷新/单据生效涉及已锁定月报由聚合/联动服务各自拒绝（照前端门禁）。
 * 派生投影锁定不写变更台账（前端 logChange 仅演示态；后端留痕载体是 lockedBy/lockedTime 本身）。
 *
 * <p>B2 挂点：locked=true 月报是 P2 薪酬核算冻结输入，薪酬模块接入时只消费锁定行。
 */
@Service("monthlyLockService")
@RequiredArgsConstructor
public class MonthlyLockServiceImpl implements MonthlyLockService {

    private final HrAttendanceMonthlyRepository monthlyRepository;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "月报不存在";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void lock(Long id) {
        HrAttendanceMonthly row = requireExists(id);
        if (Boolean.TRUE.equals(row.getLocked())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        row.setLocked(true);
        row.setLockedBy(operatorAccount());
        row.setLockedTime(now);
        row.setUpdateBy(HrAudit.userIdStr());
        row.setUpdateTime(now);
        requireSaved(monthlyRepository.updateById(row));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unlock(Long id) {
        HrAttendanceMonthly row = requireExists(id);
        if (!Boolean.TRUE.equals(row.getLocked())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        row.setLocked(false);
        row.setLockedBy("");
        row.setLockedTime(null);
        row.setUpdateBy(HrAudit.userIdStr());
        row.setUpdateTime(now);
        requireSaved(monthlyRepository.updateById(row));
    }

    private HrAttendanceMonthly requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("月报 id 不能为空");
        }
        HrAttendanceMonthly row = monthlyRepository.selectById(id);
        if (row == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return row;
    }

    private void requireSaved(int updated) {
        if (updated == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /** lockedBy=登录账号（实体列注释口径）；无登录态兜底 system（HrAudit 同口径） */
    private String operatorAccount() {
        try {
            String username = LoginHelper.getUsername();
            return StringUtils.isNotBlank(username) ? username : "system";
        } catch (Exception e) {
            return "system";
        }
    }
}
