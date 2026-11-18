package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrWorkExpCmd;
import org.flowengine.hr.application.core.query.HrWorkExpQuery;
import org.flowengine.hr.application.core.service.HrWorkExpApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrWorkExp;
import org.flowengine.hr.domain.core.repository.HrWorkExpRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 工作经历应用服务实现。
 * 20261117-chenweihua：userId 归属不可迁移；起始≤结束日期校验。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrWorkExpApplicationService")
@RequiredArgsConstructor
public class HrWorkExpApplicationServiceImpl implements HrWorkExpApplicationService {

    private final HrWorkExpRepository workExpRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "工作经历不存在或已删除";

    @Override
    public PageResult<HrWorkExp> page(int pageNum, int pageSize, HrWorkExpQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrWorkExp condition = new HrWorkExp();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setCompany(query.getCompany());
        }
        return workExpRepository.selectPage(num, size, condition);
    }

    @Override
    public HrWorkExp detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrWorkExpCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("工作经历信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        if (StringUtils.isBlank(cmd.getCompany())) {
            throw new ServiceException("请填写公司名称");
        }
        LocalDate startDate = HrDates.parse(cmd.getStartDate(), "起始");
        LocalDate endDate = HrDates.parse(cmd.getEndDate(), "结束");
        validateDateOrder(startDate, endDate);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrWorkExp entity = new HrWorkExp();
        entity.setUserId(cmd.getUserId());
        entity.setCompany(cmd.getCompany().trim());
        entity.setPosition(cmd.getPosition());
        entity.setStartDate(startDate);
        entity.setEndDate(endDate);
        entity.setDescription(cmd.getDescription());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return workExpRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrWorkExpCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("工作经历 id 不能为空");
        }
        HrWorkExp exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getCompany())) {
            throw new ServiceException("请填写公司名称");
        }
        // 先读后改：不碰 userId
        exist.setCompany(cmd.getCompany().trim());
        if (cmd.getPosition() != null) {
            exist.setPosition(cmd.getPosition());
        }
        if (cmd.getStartDate() != null) {
            exist.setStartDate(HrDates.parse(cmd.getStartDate(), "起始"));
        }
        if (cmd.getEndDate() != null) {
            exist.setEndDate(HrDates.parse(cmd.getEndDate(), "结束"));
        }
        if (cmd.getDescription() != null) {
            exist.setDescription(cmd.getDescription());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        validateDateOrder(exist.getStartDate(), exist.getEndDate());
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (workExpRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的工作经历");
        }
        workExpRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrWorkExp requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("工作经历 id 不能为空");
        }
        HrWorkExp exist = workExpRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateDateOrder(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new ServiceException("起始日期不能晚于结束日期");
        }
    }
}