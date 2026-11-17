package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerSellOutSummaryCmd;
import org.flowengine.partner.application.service.FePartnerSellOutService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOut;
import org.flowengine.partner.domain.query.FePartnerSellOutQuery;
import org.flowengine.partner.domain.repository.FePartnerSellOutRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 动销汇总应用服务实现（契约 03 卷通用资源 sellOut / 附录 A.46，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；桥接简化形状，与专项终端动销订单
 * （channel/sellout）是两个资源。必填口径按 DDL NN 列（dealer/period/sku），
 * 数量/金额缺省 0；修改部分更新 + version 乐观锁。
 *
 * <p>入参为 {@link PartnerSellOutSummaryCmd}（避免与终端报单 PartnerSelloutCmd
 * 在大小写不敏感文件系统同名冲突，命名说明见 cmd 注释）。</p>
 */
@Slf4j
@Service("partnerSellOutService")
@RequiredArgsConstructor
public class FePartnerSellOutServiceImpl implements FePartnerSellOutService {

    private final FePartnerSellOutRepository sellOutRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "动销汇总不存在或已删除";
    private static final String SCOPE_LABEL = "动销汇总";

    @Override
    public PageResult<FePartnerSellOut> page(int pageNum, int pageSize, FePartnerSellOutQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerSellOutQuery q = query == null ? new FePartnerSellOutQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return sellOutRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getPeriod(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerSellOut detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerSellOutSummaryCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("动销汇总信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getPeriod(), "期间为必填项");
        requireText(cmd.getSku(), "SKU 为必填项");

        FePartnerSellOut entity = new FePartnerSellOut();
        entity.setDealer(cmd.getDealer().trim());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setSku(cmd.getSku().trim());
        entity.setSold(cmd.getSold() == null ? BigDecimal.ZERO : cmd.getSold());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return sellOutRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerSellOutSummaryCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("动销汇总 id 不能为空");
        }
        FePartnerSellOut entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getSku() != null) {
            requireText(cmd.getSku(), "SKU 为必填项");
            entity.setSku(cmd.getSku().trim());
        }
        if (cmd.getSold() != null) {
            entity.setSold(cmd.getSold());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        stampUpdate(entity);
        if (sellOutRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的动销汇总");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        sellOutRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerSellOut requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("动销汇总 id 不能为空");
        }
        FePartnerSellOut entity = sellOutRepository.selectById(id);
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

    private void fillOwnerFromLogin(FePartnerSellOut e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerSellOut e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSellOut e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}