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
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期余额应用服务实现。
 * 员工×类型×年度唯一（DB 部分唯一索引 uk_hr_leave_balance 兜底，服务层前置查重
 * 中文提示——前端 leave-balance.vue saveGrant「该员工该年度已发放此假期类型，禁止重复发放」同口径，TC-ATT-11）。
 *
 * <p>留痕裁决（，B1-T3 修复轮 R1，Important-1/2 一并收口）：通用 CRUD 是前端后台态契约
 * （demo/source.ts L50-51 通用表映射；leave-balance.vue saveGrant/freezeLeave/saveSettle 由前端客户端编排
 * 成对写余额+流水），本服务 create/update 纯 CRUD、不副作用写 leaveBalanceLog——防与前端成对写叠加双份流水。
 * 留痕责任归调用方（前端成对写 / T5 专用端点原子写）；原 T3 kind 映射裁决随之作废（本服务不再产任何流水）。
 * settle 是离职结算专用幂等标记+P2 折薪天数载体（saveSettle 以 kind=settle 判重），禁通用调整占用。
 * B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrLeaveBalanceApplicationService")
@RequiredArgsConstructor
public class HrLeaveBalanceApplicationServiceImpl implements HrLeaveBalanceApplicationService {

    private final HrLeaveBalanceRepository leaveBalanceRepository;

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
        HrLeaveBalance.requireGrantTarget(cmd.getUserId(), cmd.getLeaveTypeId(), cmd.getYear());
        if (leaveBalanceRepository.selectByUserTypeYear(cmd.getUserId(), cmd.getLeaveTypeId(), cmd.getYear()) != null) {
            throw new ServiceException(DUPLICATE_MSG);
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrLeaveBalance entity = new HrLeaveBalance();
        entity.setUserId(cmd.getUserId());
        entity.setLeaveTypeId(cmd.getLeaveTypeId());
        entity.setYear(cmd.getYear());
        entity.setQuota(HrLeaveBalance.nonNegativeDays(cmd.getQuota(), "年度额度"));
        entity.setUsed(HrLeaveBalance.nonNegativeDays(cmd.getUsed(), "已使用"));
        entity.setFrozen(HrLeaveBalance.nonNegativeDays(cmd.getFrozen(), "冻结"));
        entity.setRemark(cmd.getRemark());
        entity.initForCreate(operator, now);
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
        // 先读后改：不碰 userId/leaveTypeId/year（账本归属三元组不可迁移，照 B0 userId 防护）；
        // 补丁语义与 revision 回退见 HrLeaveBalance.applyUpdateFrom
        HrLeaveBalance patch = new HrLeaveBalance();
        patch.setQuota(cmd.getQuota());
        patch.setUsed(cmd.getUsed());
        patch.setFrozen(cmd.getFrozen());
        patch.setRemark(cmd.getRemark());
        patch.setRevision(cmd.getRevision());
        exist.applyUpdateFrom(patch);
        exist.markUpdated(HrAudit.userIdStr(), LocalDateTime.now());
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
}
