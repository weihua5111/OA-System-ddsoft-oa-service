package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrOffboardingCmd;
import org.flowengine.hr.application.core.query.HrOffboardingQuery;
import org.flowengine.hr.application.core.service.HrOffboardingApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.repository.HrOffboardingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 离职单应用服务实现。
 * 20261117-chenweihua：handover/attachments JSON 整块 String 透传；单据审批字段服务端维护（创建置 draft）；
 * userId 归属不可迁移；生效联动（停用账号/结算）属 T6。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrOffboardingApplicationService")
@RequiredArgsConstructor
public class HrOffboardingApplicationServiceImpl implements HrOffboardingApplicationService {

    private final HrOffboardingRepository offboardingRepository;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "离职单不存在或已删除";

    @Override
    public PageResult<HrOffboarding> page(int pageNum, int pageSize, HrOffboardingQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrOffboarding condition = new HrOffboarding();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setType(query.getType());
            condition.setApprovalStatus(query.getStatus());
        }
        return offboardingRepository.selectPage(num, size, condition);
    }

    @Override
    public HrOffboarding detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrOffboardingCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("离职单信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        if (StringUtils.isBlank(cmd.getType())) {
            throw new ServiceException("请选择离职类型");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrOffboarding entity = new HrOffboarding();
        entity.setUserId(cmd.getUserId());
        entity.setType(cmd.getType().trim());
        entity.setLastWorkDate(HrDates.parse(cmd.getLastWorkDate(), "最后工作日"));
        entity.setReason(cmd.getReason());
        entity.setHandover(cmd.getHandover());
        entity.setSettlementDays(cmd.getSettlementDays());
        entity.setAttachments(cmd.getAttachments());
        entity.setRemark(cmd.getRemark());
        entity.setApprovalStatus(DOC_DRAFT);
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return offboardingRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrOffboardingCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("离职单 id 不能为空");
        }
        HrOffboarding exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/审批字段
        if (StringUtils.isNotBlank(cmd.getType())) {
            exist.setType(cmd.getType().trim());
        }
        if (cmd.getLastWorkDate() != null) {
            exist.setLastWorkDate(HrDates.parse(cmd.getLastWorkDate(), "最后工作日"));
        }
        if (cmd.getReason() != null) {
            exist.setReason(cmd.getReason());
        }
        if (cmd.getHandover() != null) {
            exist.setHandover(cmd.getHandover());
        }
        if (cmd.getSettlementDays() != null) {
            exist.setSettlementDays(cmd.getSettlementDays());
        }
        if (cmd.getAttachments() != null) {
            exist.setAttachments(cmd.getAttachments());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (offboardingRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的离职单");
        }
        offboardingRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrOffboarding requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("离职单 id 不能为空");
        }
        HrOffboarding exist = offboardingRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}