package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerContractRelCmd;
import org.flowengine.partner.application.service.FePartnerContractRelService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.enums.PartnerContractStatusEnum;
import org.flowengine.partner.domain.query.FePartnerContractRelQuery;
import org.flowengine.partner.domain.repository.FePartnerContractRelRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴合同/客户关联应用服务（契约 01 卷资源 contractRel，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（合同关联端口 + 主档端口）。
 *
 * <p><b>归属借父伙伴推导</b>：合同关联表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 收敛；单条操作加载父伙伴后走 {@link PartnerScopeGuard#assertScope}。
 *
 * <p><b>合同/客户关联共用一资源</b>：contractType 区分 contract / customer，不另建客户关联资源。
 * <b>partnerId 不可变更</b>：修改以存量记录的 partnerId 为准。
 */
@Slf4j
@Service("partnerContractRelService")
@RequiredArgsConstructor
public class FePartnerContractRelServiceImpl implements FePartnerContractRelService {

    private final FePartnerContractRelRepository contractRelRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "合同关联不存在或已删除";

    @Override
    public PageResult<FePartnerContractRel> page(int pageNum, int pageSize, FePartnerContractRelQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerContractRelQuery effective = query == null ? new FePartnerContractRelQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return contractRelRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerContractRel detail(Long id) {
        FePartnerContractRel exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerContractRelCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("合同关联信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getContractNo())) {
            throw new ServiceException("合同编号不能为空");
        }
        validateStatus(cmd.getStatus());
        assertParentScope(cmd.getPartnerId());

        FePartnerContractRel entity = new FePartnerContractRel();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setContractNo(cmd.getContractNo().trim());
        entity.setContractName(cmd.getContractName());
        entity.setContractType(cmd.getContractType());
        entity.setAmount(cmd.getAmount());
        entity.setSignDate(cmd.getSignDate());
        entity.setExpireDate(cmd.getExpireDate());
        entity.setStatus(StringUtils.isBlank(cmd.getStatus())
                ? PartnerContractStatusEnum.PENDING_SIGN.getCode() : cmd.getStatus());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return contractRelRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerContractRelCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("合同关联 id 不能为空");
        }
        FePartnerContractRel exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getContractNo())) {
            throw new ServiceException("合同编号不能为空");
        }
        validateStatus(cmd.getStatus());
        assertParentScope(exist.getPartnerId());

        exist.setContractNo(cmd.getContractNo().trim());
        exist.setContractName(cmd.getContractName());
        exist.setContractType(cmd.getContractType());
        exist.setAmount(cmd.getAmount());
        exist.setSignDate(cmd.getSignDate());
        exist.setExpireDate(cmd.getExpireDate());
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            exist.setStatus(cmd.getStatus());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (contractRelRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的合同关联");
        }
        for (Long id : ids) {
            FePartnerContractRel exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        contractRelRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerContractRel requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("合同关联 id 不能为空");
        }
        FePartnerContractRel exist = contractRelRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    private void validateStatus(String status) {
        if (StringUtils.isNotBlank(status) && !PartnerContractStatusEnum.isValid(status)) {
            throw new ServiceException("合同状态取值非法：" + status);
        }
    }
}
