package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerStoreCmd;
import org.flowengine.partner.application.service.FePartnerStoreService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStore;
import org.flowengine.partner.domain.enums.PartnerStoreOpenStatusEnum;
import org.flowengine.partner.domain.query.FePartnerStoreQuery;
import org.flowengine.partner.domain.repository.FePartnerStoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 门店档案应用服务实现（契约 03 卷通用资源 store / 附录 A.47，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；桥接简化形状，与专项终端门店
 * （channel/store）是两个资源。必填口径按 DDL NN 列（dealer/name/city），
 * 面积缺省 0、status 缺省 open；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerStoreService")
@RequiredArgsConstructor
public class FePartnerStoreServiceImpl implements FePartnerStoreService {

    private final FePartnerStoreRepository storeRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "门店档案不存在或已删除";
    private static final String SCOPE_LABEL = "门店档案";

    @Override
    public PageResult<FePartnerStore> page(int pageNum, int pageSize, FePartnerStoreQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerStoreQuery q = query == null ? new FePartnerStoreQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return storeRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getStatus(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerStore detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerStoreCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("门店档案信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getName(), "门店名称为必填项");
        requireText(cmd.getCity(), "城市为必填项");
        String status = StringUtils.isBlank(cmd.getStatus())
                ? PartnerStoreOpenStatusEnum.OPEN.getCode() : cmd.getStatus().trim();
        validateStatus(status);

        FePartnerStore entity = new FePartnerStore();
        entity.setDealer(cmd.getDealer().trim());
        entity.setName(cmd.getName().trim());
        entity.setCity(cmd.getCity().trim());
        entity.setArea(cmd.getArea() == null ? BigDecimal.ZERO : cmd.getArea());
        entity.setStatus(status);
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return storeRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerStoreCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("门店档案 id 不能为空");
        }
        FePartnerStore entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getName() != null) {
            requireText(cmd.getName(), "门店名称为必填项");
            entity.setName(cmd.getName().trim());
        }
        if (cmd.getCity() != null) {
            requireText(cmd.getCity(), "城市为必填项");
            entity.setCity(cmd.getCity().trim());
        }
        if (cmd.getArea() != null) {
            entity.setArea(cmd.getArea());
        }
        if (cmd.getStatus() != null) {
            String status = StringUtils.isBlank(cmd.getStatus())
                    ? PartnerStoreOpenStatusEnum.OPEN.getCode() : cmd.getStatus().trim();
            validateStatus(status);
            entity.setStatus(status);
        }
        stampUpdate(entity);
        if (storeRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的门店档案");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        storeRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerStore requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("门店档案 id 不能为空");
        }
        FePartnerStore entity = storeRepository.selectById(id);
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
        if (!PartnerStoreOpenStatusEnum.isValid(status)) {
            throw new ServiceException("门店状态非法");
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

    private void fillOwnerFromLogin(FePartnerStore e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerStore e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerStore e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}