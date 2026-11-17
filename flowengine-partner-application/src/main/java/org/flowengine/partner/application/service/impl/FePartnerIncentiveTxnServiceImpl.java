package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerIncentiveTxnCmd;
import org.flowengine.partner.application.service.FePartnerIncentiveTxnService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.enums.PartnerIncentiveBaseEnum;
import org.flowengine.partner.domain.query.FePartnerIncentiveTxnQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentiveTxnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 激励交易流水应用服务实现（契约 04 卷专项族 incentive / 附录 A.50，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；txnType 收 sell_in/sell_out/invoice 三值
 * （invoice 不参与计提引擎取数）；必填口径按 DDL NN 列（partnerId/txnType/period/product/sourceDoc/txnDate）；
 * txnDate 服务层先校验 yyyy-MM-dd（与 Converter 同文案）；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerIncentiveTxnService")
@RequiredArgsConstructor
public class FePartnerIncentiveTxnServiceImpl implements FePartnerIncentiveTxnService {

    private final FePartnerIncentiveTxnRepository incentiveTxnRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "激励交易流水不存在或已删除";
    private static final String SCOPE_LABEL = "激励交易流水";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerIncentiveTxn> page(int pageNum, int pageSize, FePartnerIncentiveTxnQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerIncentiveTxnQuery q = query == null ? new FePartnerIncentiveTxnQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return incentiveTxnRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerIncentiveTxn detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerIncentiveTxnCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("激励交易流水信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择伙伴");
        }
        requireText(cmd.getTxnType(), "交易类型为必填项");
        requireTxnType(cmd.getTxnType().trim());
        requireText(cmd.getPeriod(), "期间为必填项");
        requireText(cmd.getProduct(), "产品为必填项");
        requireText(cmd.getSourceDoc(), "来源单据号为必填项");
        requireText(cmd.getTxnDate(), "交易日期为必填项");
        requireDate(cmd.getTxnDate(), "交易日期");

        FePartnerIncentiveTxn entity = new FePartnerIncentiveTxn();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setTxnType(cmd.getTxnType().trim());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setProduct(cmd.getProduct().trim());
        entity.setQty(cmd.getQty() == null ? 0 : cmd.getQty());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setTxnDate(cmd.getTxnDate().trim());
        entity.setSourceDoc(cmd.getSourceDoc().trim());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return incentiveTxnRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerIncentiveTxnCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("激励交易流水 id 不能为空");
        }
        FePartnerIncentiveTxn entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getTxnType() != null) {
            requireText(cmd.getTxnType(), "交易类型为必填项");
            requireTxnType(cmd.getTxnType().trim());
            entity.setTxnType(cmd.getTxnType().trim());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getProduct() != null) {
            requireText(cmd.getProduct(), "产品为必填项");
            entity.setProduct(cmd.getProduct().trim());
        }
        if (cmd.getQty() != null) {
            entity.setQty(cmd.getQty());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getTxnDate() != null) {
            requireText(cmd.getTxnDate(), "交易日期为必填项");
            requireDate(cmd.getTxnDate(), "交易日期");
            entity.setTxnDate(cmd.getTxnDate().trim());
        }
        if (cmd.getSourceDoc() != null) {
            requireText(cmd.getSourceDoc(), "来源单据号为必填项");
            entity.setSourceDoc(cmd.getSourceDoc().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (incentiveTxnRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的激励交易流水");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        incentiveTxnRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerIncentiveTxn requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("激励交易流水 id 不能为空");
        }
        FePartnerIncentiveTxn entity = incentiveTxnRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    /** txnType 三值：sell_in/sell_out（计提基准枚举）+ invoice（发票流水，不参与引擎取数） */
    private void requireTxnType(String txnType) {
        if (!PartnerIncentiveBaseEnum.isValid(txnType) && !"invoice".equals(txnType)) {
            throw new ServiceException("交易类型不正确，应为 sell_in/sell_out/invoice");
        }
    }

    private void requireDate(String value, String label) {
        try {
            LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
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

    private void fillOwnerFromLogin(FePartnerIncentiveTxn e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerIncentiveTxn e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerIncentiveTxn e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}