package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrSalaryHistoryCmd;
import org.flowengine.hr.application.core.query.HrSalaryHistoryQuery;
import org.flowengine.hr.application.core.service.HrSalaryHistoryApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 薪资沿革应用服务实现（只增不改不删）。
 * 20261117-chenweihua：薪资敏感字段，展示侧掩码由 Controller/权限层负责（B0-T5）；
 * 仓储端口无 update/delete，本服务只建 create+page+按员工列表。
 */
@Service("hrSalaryHistoryApplicationService")
@RequiredArgsConstructor
public class HrSalaryHistoryApplicationServiceImpl implements HrSalaryHistoryApplicationService {

    private final HrSalaryHistoryRepository salaryHistoryRepository;

    private static final String FLAG_OFF = "0";

    @Override
    public PageResult<HrSalaryHistory> page(int pageNum, int pageSize, HrSalaryHistoryQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSalaryHistory condition = new HrSalaryHistory();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setSourceDoc(query.getSourceDoc());
        }
        return salaryHistoryRepository.selectPage(num, size, condition);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrSalaryHistoryCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("薪资沿革信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        LocalDate effectDate = HrDates.parse(cmd.getEffectDate(), "生效");
        if (effectDate == null) {
            throw new ServiceException("请填写生效日期");
        }
        if (cmd.getSalary() == null) {
            throw new ServiceException("请填写薪资");
        }
        if (cmd.getSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("薪资不能为负数");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrSalaryHistory entity = new HrSalaryHistory();
        entity.setUserId(cmd.getUserId());
        entity.setEffectDate(effectDate);
        entity.setSalary(cmd.getSalary());
        entity.setSourceDoc(cmd.getSourceDoc());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return salaryHistoryRepository.append(entity);
    }

    @Override
    public List<HrSalaryHistory> listByUserId(Long userId) {
        if (userId == null) {
            throw new ServiceException("员工 id 不能为空");
        }
        return salaryHistoryRepository.selectByUserId(userId);
    }
}