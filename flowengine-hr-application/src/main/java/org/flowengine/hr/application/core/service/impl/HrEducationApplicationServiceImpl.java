package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrEducationCmd;
import org.flowengine.hr.application.core.query.HrEducationQuery;
import org.flowengine.hr.application.core.service.HrEducationApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrEducation;
import org.flowengine.hr.domain.core.repository.HrEducationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 教育经历应用服务实现。
 * 20261117-chenweihua：userId 归属不可迁移；入学≤毕业日期校验。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrEducationApplicationService")
@RequiredArgsConstructor
public class HrEducationApplicationServiceImpl implements HrEducationApplicationService {

    private final HrEducationRepository educationRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "教育经历不存在或已删除";

    @Override
    public PageResult<HrEducation> page(int pageNum, int pageSize, HrEducationQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrEducation condition = new HrEducation();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setSchool(query.getSchool());
            condition.setDegree(query.getDegree());
        }
        return educationRepository.selectPage(num, size, condition);
    }

    @Override
    public HrEducation detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrEducationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("教育经历信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        if (StringUtils.isBlank(cmd.getSchool())) {
            throw new ServiceException("请填写学校");
        }
        LocalDate startDate = HrDates.parse(cmd.getStartDate(), "入学");
        LocalDate endDate = HrDates.parse(cmd.getEndDate(), "毕业");
        validateDateOrder(startDate, endDate);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrEducation entity = new HrEducation();
        entity.setUserId(cmd.getUserId());
        entity.setSchool(cmd.getSchool().trim());
        entity.setMajor(cmd.getMajor());
        entity.setDegree(cmd.getDegree());
        entity.setStartDate(startDate);
        entity.setEndDate(endDate);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return educationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrEducationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("教育经历 id 不能为空");
        }
        HrEducation exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getSchool())) {
            throw new ServiceException("请填写学校");
        }
        // 先读后改：不碰 userId
        exist.setSchool(cmd.getSchool().trim());
        if (cmd.getMajor() != null) {
            exist.setMajor(cmd.getMajor());
        }
        if (cmd.getDegree() != null) {
            exist.setDegree(cmd.getDegree());
        }
        if (cmd.getStartDate() != null) {
            exist.setStartDate(HrDates.parse(cmd.getStartDate(), "入学"));
        }
        if (cmd.getEndDate() != null) {
            exist.setEndDate(HrDates.parse(cmd.getEndDate(), "毕业"));
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        validateDateOrder(exist.getStartDate(), exist.getEndDate());
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (educationRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的教育经历");
        }
        educationRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrEducation requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("教育经历 id 不能为空");
        }
        HrEducation exist = educationRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateDateOrder(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new ServiceException("入学日期不能晚于毕业日期");
        }
    }
}