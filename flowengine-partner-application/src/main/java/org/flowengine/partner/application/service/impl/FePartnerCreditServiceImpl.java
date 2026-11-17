package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerCreditCmd;
import org.flowengine.partner.application.service.FePartnerCreditService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.domain.enums.PartnerCreditStatusEnum;
import org.flowengine.partner.domain.query.FePartnerCreditQuery;
import org.flowengine.partner.domain.repository.FePartnerChannelOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerCreditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 授信台账应用服务实现（契约 03 卷通用资源 credit / 附录 A.35 + §3.5 occupied，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；必填口径按 DDL NN 列（dealer），
 * 金额缺省 0、terms 缺省「月结30」、status 缺省 normal；修改部分更新 + version 乐观锁。
 *
 * <p><b>一伙伴一行</b>：partnerId 非空时查重（部分唯一索引兜底）；
 * 授权新建副作用的 upsert 在 {@link FePartnerAuthorizationServiceImpl}，本服务只做通用 CRUD。</p>
 *
 * <p><b>occupied 口径（03 卷）</b>：该伙伴 open 渠道订单合计；
 * 04 卷配额落地后补「配额已占用」部分（契约 §3.5 合计口径）。</p>
 */
@Slf4j
@Service("partnerCreditService")
@RequiredArgsConstructor
public class FePartnerCreditServiceImpl implements FePartnerCreditService {

    private final FePartnerCreditRepository creditRepository;
    private final FePartnerChannelOrderRepository channelOrderRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "授信台账不存在或已删除";
    private static final String SCOPE_LABEL = "授信台账";
    private static final String DEFAULT_TERMS = "月结30";
    private static final String DUPLICATE_MSG = "该伙伴已存在授信台账，一个伙伴只允许一行";

    @Override
    public PageResult<FePartnerCredit> page(int pageNum, int pageSize, FePartnerCreditQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerCreditQuery q = query == null ? new FePartnerCreditQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return creditRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getStatus(), q.getPartnerId(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerCredit detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerCreditCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("授信台账信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        if (cmd.getPartnerId() != null && creditRepository.selectByPartnerId(cmd.getPartnerId()) != null) {
            throw new ServiceException(DUPLICATE_MSG);
        }
        String status = StringUtils.isBlank(cmd.getStatus())
                ? PartnerCreditStatusEnum.NORMAL.getCode() : cmd.getStatus().trim();
        validateStatus(status);

        FePartnerCredit entity = new FePartnerCredit();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setDealer(cmd.getDealer().trim());
        entity.setLimit(cmd.getLimit() == null ? BigDecimal.ZERO : cmd.getLimit());
        entity.setUsed(cmd.getUsed() == null ? BigDecimal.ZERO : cmd.getUsed());
        entity.setTerms(StringUtils.isBlank(cmd.getTerms()) ? DEFAULT_TERMS : cmd.getTerms().trim());
        entity.setStatus(status);
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return creditRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerCreditCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("授信台账 id 不能为空");
        }
        FePartnerCredit entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null && !cmd.getPartnerId().equals(entity.getPartnerId())) {
            if (creditRepository.selectByPartnerId(cmd.getPartnerId()) != null) {
                throw new ServiceException(DUPLICATE_MSG);
            }
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getLimit() != null) {
            entity.setLimit(cmd.getLimit());
        }
        if (cmd.getUsed() != null) {
            entity.setUsed(cmd.getUsed());
        }
        if (cmd.getTerms() != null) {
            entity.setTerms(StringUtils.isBlank(cmd.getTerms()) ? DEFAULT_TERMS : cmd.getTerms().trim());
        }
        if (cmd.getStatus() != null) {
            String status = StringUtils.isBlank(cmd.getStatus())
                    ? PartnerCreditStatusEnum.NORMAL.getCode() : cmd.getStatus().trim();
            validateStatus(status);
            entity.setStatus(status);
        }
        stampUpdate(entity);
        if (creditRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的授信台账");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        creditRepository.deleteByIds(ids);
    }

    @Override
    public BigDecimal occupied(Long partnerId) {
        if (partnerId == null) {
            throw new ServiceException("伙伴 id 不能为空");
        }
        BigDecimal sum = channelOrderRepository.sumOpenAmountByPartnerId(partnerId);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    // ==================== 私有辅助 ====================

    private FePartnerCredit requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("授信台账 id 不能为空");
        }
        FePartnerCredit entity = creditRepository.selectById(id);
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
        if (!PartnerCreditStatusEnum.isValid(status)) {
            throw new ServiceException("授信状态非法");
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

    private void fillOwnerFromLogin(FePartnerCredit e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerCredit e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerCredit e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}