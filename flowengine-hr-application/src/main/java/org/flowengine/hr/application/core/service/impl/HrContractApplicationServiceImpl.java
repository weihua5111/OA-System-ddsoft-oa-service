package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrContractCmd;
import org.flowengine.hr.application.core.query.HrContractQuery;
import org.flowengine.hr.application.core.service.HrContractApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 合同应用服务实现。
 * 20261117-chenweihua：日期先后校验（签署≤起始≤到期）；单据审批字段（approvalStatus/processInstanceId/
 * approvedBy/approvedTime/approvalComment）服务端维护，通用 update 一律不覆盖；userId 归属不可迁移。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrContractApplicationService")
@RequiredArgsConstructor
public class HrContractApplicationServiceImpl implements HrContractApplicationService {

    private final HrContractRepository contractRepository;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String STATUS_ACTIVE = "active";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "合同不存在或已删除";
    /** 20261117-chenweihua：合同状态五值白名单（与前端 core.ts contractStatus union 同口径） */
    private static final List<String> CONTRACT_STATUSES = List.of("active", "expiring", "expired", "terminated", "renewed");

    @Override
    public PageResult<HrContract> page(int pageNum, int pageSize, HrContractQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrContract condition = new HrContract();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setType(query.getType());
            condition.setContractStatus(query.getContractStatus());
            condition.setApprovalStatus(query.getStatus());
        }
        return contractRepository.selectPage(num, size, condition);
    }

    @Override
    public HrContract detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrContractCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("合同信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        if (StringUtils.isBlank(cmd.getType())) {
            throw new ServiceException("请选择合同类型");
        }
        LocalDate signDate = HrDates.parse(cmd.getSignDate(), "签署");
        LocalDate startDate = HrDates.parse(cmd.getStartDate(), "起始");
        LocalDate endDate = HrDates.parse(cmd.getEndDate(), "到期");
        validateDateOrder(signDate, startDate, endDate);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrContract entity = new HrContract();
        entity.setUserId(cmd.getUserId());
        entity.setType(cmd.getType().trim());
        entity.setSignDate(signDate);
        entity.setStartDate(startDate);
        entity.setEndDate(endDate);
        entity.setSignTimes(cmd.getSignTimes());
        entity.setParentId(cmd.getParentId());
        String contractStatus = StringUtils.isBlank(cmd.getContractStatus()) ? STATUS_ACTIVE : cmd.getContractStatus();
        validateContractStatus(contractStatus);
        entity.setContractStatus(contractStatus);
        entity.setAttachments(cmd.getAttachments());
        entity.setRemark(cmd.getRemark());
        entity.setApprovalStatus(DOC_DRAFT);
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return contractRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrContractCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("合同 id 不能为空");
        }
        HrContract exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/审批字段；可选日期空串表示清空
        if (StringUtils.isNotBlank(cmd.getType())) {
            exist.setType(cmd.getType().trim());
        }
        if (cmd.getSignDate() != null) {
            exist.setSignDate(HrDates.parse(cmd.getSignDate(), "签署"));
        }
        if (cmd.getStartDate() != null) {
            exist.setStartDate(HrDates.parse(cmd.getStartDate(), "起始"));
        }
        if (cmd.getEndDate() != null) {
            exist.setEndDate(HrDates.parse(cmd.getEndDate(), "到期"));
        }
        if (cmd.getSignTimes() != null) {
            exist.setSignTimes(cmd.getSignTimes());
        }
        if (cmd.getParentId() != null) {
            exist.setParentId(cmd.getParentId());
        }
        if (StringUtils.isNotBlank(cmd.getContractStatus())) {
            validateContractStatus(cmd.getContractStatus());
            exist.setContractStatus(cmd.getContractStatus());
        }
        if (cmd.getAttachments() != null) {
            exist.setAttachments(cmd.getAttachments());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        validateDateOrder(exist.getSignDate(), exist.getStartDate(), exist.getEndDate());
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (contractRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的合同");
        }
        contractRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrContract requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("合同 id 不能为空");
        }
        HrContract exist = contractRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateDateOrder(LocalDate signDate, LocalDate startDate, LocalDate endDate) {
        if (signDate != null && startDate != null && signDate.isAfter(startDate)) {
            throw new ServiceException("签署日期不能晚于合同起始日期");
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new ServiceException("合同起始日期不能晚于到期日期");
        }
    }

    /** 20261117-chenweihua：照 validateKind 口径，非白名单值拒绝落库 */
    private void validateContractStatus(String contractStatus) {
        if (!CONTRACT_STATUSES.contains(contractStatus)) {
            throw new ServiceException("合同状态非法，应为 active/expiring/expired/terminated/renewed");
        }
    }
}