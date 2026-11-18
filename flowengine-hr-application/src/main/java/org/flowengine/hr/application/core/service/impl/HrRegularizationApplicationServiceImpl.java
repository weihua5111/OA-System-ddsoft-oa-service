package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrRegularizationCmd;
import org.flowengine.hr.application.core.query.HrRegularizationQuery;
import org.flowengine.hr.application.core.service.HrRegularizationApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.repository.HrRegularizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 转正单应用服务实现。
 * 20261117-chenweihua：单据审批字段服务端维护（创建置 draft）；userId 归属不可迁移；
 * 生效联动（改职级/薪资/员工状态）属 T6。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrRegularizationApplicationService")
@RequiredArgsConstructor
public class HrRegularizationApplicationServiceImpl implements HrRegularizationApplicationService {

    private final HrRegularizationRepository regularizationRepository;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "转正单不存在或已删除";

    @Override
    public PageResult<HrRegularization> page(int pageNum, int pageSize, HrRegularizationQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrRegularization condition = new HrRegularization();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setNewLevelId(query.getNewLevelId());
            condition.setApprovalStatus(query.getStatus());
        }
        return regularizationRepository.selectPage(num, size, condition);
    }

    @Override
    public HrRegularization detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrRegularizationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("转正单信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrRegularization entity = new HrRegularization();
        entity.setUserId(cmd.getUserId());
        entity.setRegularDate(HrDates.parse(cmd.getRegularDate(), "转正"));
        entity.setNewLevelId(cmd.getNewLevelId());
        entity.setNewSalary(cmd.getNewSalary());
        entity.setSummary(cmd.getSummary());
        entity.setEvaluation(cmd.getEvaluation());
        entity.setRemark(cmd.getRemark());
        entity.setApprovalStatus(DOC_DRAFT);
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return regularizationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrRegularizationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("转正单 id 不能为空");
        }
        HrRegularization exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/审批字段
        if (cmd.getRegularDate() != null) {
            exist.setRegularDate(HrDates.parse(cmd.getRegularDate(), "转正"));
        }
        if (cmd.getNewLevelId() != null) {
            exist.setNewLevelId(cmd.getNewLevelId());
        }
        if (cmd.getNewSalary() != null) {
            exist.setNewSalary(cmd.getNewSalary());
        }
        if (cmd.getSummary() != null) {
            exist.setSummary(cmd.getSummary());
        }
        if (cmd.getEvaluation() != null) {
            exist.setEvaluation(cmd.getEvaluation());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (regularizationRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的转正单");
        }
        regularizationRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrRegularization requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("转正单 id 不能为空");
        }
        HrRegularization exist = regularizationRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}