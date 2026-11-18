package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveBalanceQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveBalanceApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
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
 *
 * <p>留痕裁决（20261117-chenweihua，B1-T3 修复轮 R1，Important-1/2 一并收口）：通用 CRUD 是前端后台态契约
 * （demo/source.ts L50-51 通用表映射；leave-balance.vue saveGrant/freezeLeave/saveSettle 由前端客户端编排
 * 成对写余额+流水），本服务 create/update 纯 CRUD、不副作用写 leaveBalanceLog——防与前端成对写叠加双份流水。
 * 留痕责任归调用方（前端成对写 / T5 专用端点原子写）；原 T3 kind 映射裁决随之作废（本服务不再产任何流水）。
 * settle 是离职结算专用幂等标记+P2 折薪天数载体（saveSettle 以 kind=settle 判重），禁通用调整占用。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrLeaveBalanceApplicationService")
@RequiredArgsConstructor
public class HrLeaveBalanceApplicationServiceImpl implements HrLeaveBalanceApplicationService {

    private final HrLeaveBalanceRepository leaveBalanceRepository;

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
        // 纯 CRUD 不副作用写流水（R1 留痕裁决见类注释）：grant 流水由前端 saveGrant 成对写 / T5 专用端点原子写
        return leaveBalanceRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrLeaveBalanceCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("假期余额 id 不能为空");
        }
        HrLeaveBalance exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/leaveTypeId/year（账本归属三元组不可迁移，照 B0 userId 防护）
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
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        String operator = HrAudit.userIdStr();
        exist.setUpdateBy(operator);
        LocalDateTime now = LocalDateTime.now();
        exist.setUpdateTime(now);
        if (leaveBalanceRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 纯 CRUD 不副作用写流水（R1 留痕裁决见类注释）：调整流水由调用方成对写，防双份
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
}
