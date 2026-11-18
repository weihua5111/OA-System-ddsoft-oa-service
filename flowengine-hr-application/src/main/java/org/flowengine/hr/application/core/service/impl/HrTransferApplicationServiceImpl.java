package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrTransferCmd;
import org.flowengine.hr.application.core.query.HrTransferQuery;
import org.flowengine.hr.application.core.service.HrTransferApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 异动单应用服务实现。
 * 20261117-chenweihua：types/before/after JSON 整块 String 透传（before/after 映射 beforeData/afterData 列）；
 * 单据审批字段服务端维护（创建置 draft）；userId 归属不可迁移；生效联动属 T6。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrTransferApplicationService")
@RequiredArgsConstructor
public class HrTransferApplicationServiceImpl implements HrTransferApplicationService {

    private final HrTransferRepository transferRepository;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "异动单不存在或已删除";

    @Override
    public PageResult<HrTransfer> page(int pageNum, int pageSize, HrTransferQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrTransfer condition = new HrTransfer();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setApprovalStatus(query.getStatus());
        }
        return transferRepository.selectPage(num, size, condition);
    }

    @Override
    public HrTransfer detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrTransferCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("异动单信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrTransfer entity = new HrTransfer();
        entity.setUserId(cmd.getUserId());
        entity.setTypes(cmd.getTypes());
        entity.setBeforeData(cmd.getBefore());
        entity.setAfterData(cmd.getAfter());
        entity.setEffectDate(HrDates.parse(cmd.getEffectDate(), "生效"));
        entity.setReason(cmd.getReason());
        entity.setRemark(cmd.getRemark());
        entity.setApprovalStatus(DOC_DRAFT);
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return transferRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrTransferCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("异动单 id 不能为空");
        }
        HrTransfer exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/审批字段；JSON 整块非 null 即整体替换
        if (cmd.getTypes() != null) {
            exist.setTypes(cmd.getTypes());
        }
        if (cmd.getBefore() != null) {
            exist.setBeforeData(cmd.getBefore());
        }
        if (cmd.getAfter() != null) {
            exist.setAfterData(cmd.getAfter());
        }
        if (cmd.getEffectDate() != null) {
            exist.setEffectDate(HrDates.parse(cmd.getEffectDate(), "生效"));
        }
        if (cmd.getReason() != null) {
            exist.setReason(cmd.getReason());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (transferRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的异动单");
        }
        transferRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrTransfer requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("异动单 id 不能为空");
        }
        HrTransfer exist = transferRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}