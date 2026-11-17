package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerPriceViolationCmd;
import org.flowengine.partner.application.service.FePartnerPriceViolationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceViolation;
import org.flowengine.partner.domain.enums.PartnerViolationStatusEnum;
import org.flowengine.partner.domain.query.FePartnerPriceViolationQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceViolationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 价格稽查违规应用服务实现（契约 03 卷通用资源 violation / 附录 A.41，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；必填口径按 DDL NN 列
 * （dealer/type/batch/region），status 缺省 open、penalty 缺省空串；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerPriceViolationService")
@RequiredArgsConstructor
public class FePartnerPriceViolationServiceImpl implements FePartnerPriceViolationService {

    private final FePartnerPriceViolationRepository priceViolationRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格违规记录不存在或已删除";
    private static final String SCOPE_LABEL = "价格违规记录";

    @Override
    public PageResult<FePartnerPriceViolation> page(int pageNum, int pageSize, FePartnerPriceViolationQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerPriceViolationQuery q = query == null ? new FePartnerPriceViolationQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return priceViolationRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getStatus(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerPriceViolation detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPriceViolationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("价格违规信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getType(), "违规类型为必填项");
        requireText(cmd.getBatch(), "批次为必填项");
        requireText(cmd.getRegion(), "区域为必填项");
        String status = StringUtils.isBlank(cmd.getStatus())
                ? PartnerViolationStatusEnum.OPEN.getCode() : cmd.getStatus().trim();
        validateStatus(status);

        FePartnerPriceViolation entity = new FePartnerPriceViolation();
        entity.setDealer(cmd.getDealer().trim());
        entity.setType(cmd.getType().trim());
        entity.setBatch(cmd.getBatch().trim());
        entity.setRegion(cmd.getRegion().trim());
        entity.setStatus(status);
        entity.setPenalty(cmd.getPenalty() == null ? "" : cmd.getPenalty());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return priceViolationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerPriceViolationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("价格违规 id 不能为空");
        }
        FePartnerPriceViolation entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getType() != null) {
            requireText(cmd.getType(), "违规类型为必填项");
            entity.setType(cmd.getType().trim());
        }
        if (cmd.getBatch() != null) {
            requireText(cmd.getBatch(), "批次为必填项");
            entity.setBatch(cmd.getBatch().trim());
        }
        if (cmd.getRegion() != null) {
            requireText(cmd.getRegion(), "区域为必填项");
            entity.setRegion(cmd.getRegion().trim());
        }
        if (cmd.getStatus() != null) {
            String status = StringUtils.isBlank(cmd.getStatus())
                    ? PartnerViolationStatusEnum.OPEN.getCode() : cmd.getStatus().trim();
            validateStatus(status);
            entity.setStatus(status);
        }
        if (cmd.getPenalty() != null) {
            entity.setPenalty(cmd.getPenalty());
        }
        stampUpdate(entity);
        if (priceViolationRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的价格违规记录");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        priceViolationRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerPriceViolation requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("价格违规 id 不能为空");
        }
        FePartnerPriceViolation entity = priceViolationRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireText(String value, String message) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(message);
        }
    }

    private void validateStatus(String status) {
        if (!PartnerViolationStatusEnum.isValid(status)) {
            throw new ServiceException("违规状态非法");
        }
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwnerFromLogin(FePartnerPriceViolation e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerPriceViolation e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPriceViolation e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}