package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrJobLevelCmd;
import org.flowengine.hr.application.core.query.HrJobLevelQuery;
import org.flowengine.hr.application.core.service.HrJobLevelApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 职级应用服务实现（照 partner 审计/事务/乐观锁口径）。
 * 20261117-chenweihua：更新先读后改 —— 仓储 updateById 是整行 SET（null 覆盖），
 * 只覆盖 Cmd 携带的可改字段；租户列由 TenantLineInnerInterceptor 统一注入（照 partner 口径不手工 set）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrJobLevelApplicationService")
@RequiredArgsConstructor
public class HrJobLevelApplicationServiceImpl implements HrJobLevelApplicationService {

    private final HrJobLevelRepository jobLevelRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "职级不存在或已删除";

    @Override
    public PageResult<HrJobLevel> page(int pageNum, int pageSize, HrJobLevelQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrJobLevel condition = new HrJobLevel();
        if (query != null) {
            condition.setCode(query.getCode());
            condition.setName(query.getName());
            condition.setSequence(query.getSequence());
        }
        return jobLevelRepository.selectPage(num, size, condition);
    }

    @Override
    public HrJobLevel detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrJobLevelCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("职级信息不能为空");
        }
        validateRequired(cmd);
        validateSalaryBand(cmd.getSalaryMin(), cmd.getSalaryMax());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrJobLevel entity = new HrJobLevel();
        entity.setCode(cmd.getCode().trim());
        entity.setName(cmd.getName().trim());
        entity.setSequence(cmd.getSequence());
        entity.setSalaryMin(cmd.getSalaryMin());
        entity.setSalaryMax(cmd.getSalaryMax());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return jobLevelRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrJobLevelCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("职级 id 不能为空");
        }
        HrJobLevel exist = requireExists(cmd.getId());
        validateRequired(cmd);
        // 先读后改：只覆盖可改字段，id/createBy/createTime/delFlag/tenantId 不碰
        exist.setCode(cmd.getCode().trim());
        exist.setName(cmd.getName().trim());
        if (cmd.getSequence() != null) {
            exist.setSequence(cmd.getSequence());
        }
        if (cmd.getSalaryMin() != null) {
            exist.setSalaryMin(cmd.getSalaryMin());
        }
        if (cmd.getSalaryMax() != null) {
            exist.setSalaryMax(cmd.getSalaryMax());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        validateSalaryBand(exist.getSalaryMin(), exist.getSalaryMax());
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (jobLevelRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的职级");
        }
        jobLevelRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrJobLevel requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("职级 id 不能为空");
        }
        HrJobLevel exist = jobLevelRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateRequired(HrJobLevelCmd cmd) {
        if (StringUtils.isBlank(cmd.getCode())) {
            throw new ServiceException("请填写职级编码");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写职级名称");
        }
    }

    private void validateSalaryBand(BigDecimal min, BigDecimal max) {
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new ServiceException("薪资带宽下限不能大于上限");
        }
    }
}