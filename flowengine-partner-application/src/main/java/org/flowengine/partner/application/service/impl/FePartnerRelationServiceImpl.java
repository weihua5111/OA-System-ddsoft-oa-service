package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerRelationCmd;
import org.flowengine.partner.application.service.FePartnerRelationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerRelation;
import org.flowengine.partner.domain.enums.PartnerRelationTypeEnum;
import org.flowengine.partner.domain.query.FePartnerRelationQuery;
import org.flowengine.partner.domain.repository.FePartnerRelationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴间关系应用服务（契约 01 卷资源 relation，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（关系端口 + 主档端口）。
 *
 * <p><b>归属借父伙伴推导</b>：关系表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 算出可访问伙伴 id 集合后收敛；
 * 单条操作加载父伙伴后走 {@link PartnerScopeGuard#assertScope}，越权抛 403 并留痕。
 *
 * <p><b>partnerId 不可变更</b>：修改以存量记录的 partnerId 为准，关系不允许跨伙伴迁移。
 * relatedPartnerId 可为空（关联外部未建档主体），但 relatedName 必填（冗余展示依据）。
 */
@Slf4j
@Service("partnerRelationService")
@RequiredArgsConstructor
public class FePartnerRelationServiceImpl implements FePartnerRelationService {

    private final FePartnerRelationRepository relationRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "关联关系不存在或已删除";

    @Override
    public PageResult<FePartnerRelation> page(int pageNum, int pageSize, FePartnerRelationQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerRelationQuery effective = query == null ? new FePartnerRelationQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return relationRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerRelation detail(Long id) {
        FePartnerRelation exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerRelationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("关联关系信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getRelatedName())) {
            throw new ServiceException("关联伙伴名称不能为空");
        }
        validateRelationType(cmd.getRelationType());
        assertParentScope(cmd.getPartnerId());

        FePartnerRelation entity = new FePartnerRelation();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setRelatedPartnerId(cmd.getRelatedPartnerId());
        entity.setRelatedName(cmd.getRelatedName().trim());
        entity.setRelationType(cmd.getRelationType());
        entity.setDesc(cmd.getDesc());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return relationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerRelationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("关联关系 id 不能为空");
        }
        FePartnerRelation exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getRelatedName())) {
            throw new ServiceException("关联伙伴名称不能为空");
        }
        validateRelationType(cmd.getRelationType());
        assertParentScope(exist.getPartnerId());

        exist.setRelatedPartnerId(cmd.getRelatedPartnerId());
        exist.setRelatedName(cmd.getRelatedName().trim());
        exist.setRelationType(cmd.getRelationType());
        exist.setDesc(cmd.getDesc());
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (relationRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的关联关系");
        }
        for (Long id : ids) {
            FePartnerRelation exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        relationRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerRelation requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("关联关系 id 不能为空");
        }
        FePartnerRelation exist = relationRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    private void validateRelationType(String relationType) {
        if (StringUtils.isNotBlank(relationType) && !PartnerRelationTypeEnum.isValid(relationType)) {
            throw new ServiceException("关系类型取值非法：" + relationType);
        }
    }
}