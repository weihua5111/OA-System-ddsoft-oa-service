package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerContactCmd;
import org.flowengine.partner.application.service.FePartnerContactService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerContact;
import org.flowengine.partner.domain.enums.PartnerDecisionRoleEnum;
import org.flowengine.partner.domain.query.FePartnerContactQuery;
import org.flowengine.partner.domain.repository.FePartnerContactRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴联系人应用服务（契约 01 卷资源 contact，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（联系人端口 + 主档端口）。
 *
 * <p><b>归属借父伙伴推导</b>：联系人表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 算出可访问伙伴 id 集合后收敛；
 * 单条操作（detail/create/update/remove）加载父伙伴后走 {@link PartnerScopeGuard#assertScope}，
 * 与主档单条守卫同口径（超管 / 归属本人 / 同部门），越权抛 403 并留痕。
 *
 * <p><b>isPrimary 服务端收敛</b>：每伙伴至多一个主联系人（部分唯一索引兜底）。
 * 置主时先清掉同伙伴其它主联系人标志，再写当前记录。
 *
 * <p><b>partnerId 不可变更</b>：修改以存量记录的 partnerId 为准，联系人不允许跨伙伴迁移。
 */
@Slf4j
@Service("partnerContactService")
@RequiredArgsConstructor
public class FePartnerContactServiceImpl implements FePartnerContactService {

    private final FePartnerContactRepository contactRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "联系人不存在或已删除";

    @Override
    public PageResult<FePartnerContact> page(int pageNum, int pageSize, FePartnerContactQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerContactQuery effective = query == null ? new FePartnerContactQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            // 无可访问伙伴：直接空页，避免拼出非法的 IN ()
            return PageResult.empty(num, size);
        }
        return contactRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerContact detail(Long id) {
        FePartnerContact exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerContactCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("联系人信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("联系人姓名不能为空");
        }
        validateDecisionRole(cmd.getDecisionRole());
        // 父伙伴须存在且当前登录人有权操作（assertScope 对 null 父伙伴报「伙伴不存在或已删除」）
        assertParentScope(cmd.getPartnerId());

        boolean primary = Boolean.TRUE.equals(cmd.getIsPrimary());
        if (primary) {
            contactRepository.clearPrimary(cmd.getPartnerId(), null);
        }

        FePartnerContact entity = new FePartnerContact();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setName(cmd.getName().trim());
        entity.setTitle(cmd.getTitle());
        entity.setDecisionRole(cmd.getDecisionRole());
        entity.setPhone(cmd.getPhone());
        entity.setEmail(cmd.getEmail());
        entity.setIsPrimary(primary);
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return contactRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerContactCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("联系人 id 不能为空");
        }
        FePartnerContact exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("联系人姓名不能为空");
        }
        validateDecisionRole(cmd.getDecisionRole());
        // 以存量记录的父伙伴为准做范围校验（partnerId 不可变更）
        assertParentScope(exist.getPartnerId());

        boolean primary = Boolean.TRUE.equals(cmd.getIsPrimary());
        if (primary) {
            contactRepository.clearPrimary(exist.getPartnerId(), cmd.getId());
        }

        exist.setName(cmd.getName().trim());
        exist.setTitle(cmd.getTitle());
        exist.setDecisionRole(cmd.getDecisionRole());
        exist.setPhone(cmd.getPhone());
        exist.setEmail(cmd.getEmail());
        exist.setIsPrimary(primary);
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (contactRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的联系人");
        }
        for (Long id : ids) {
            FePartnerContact exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        contactRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerContact requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("联系人 id 不能为空");
        }
        FePartnerContact exist = contactRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 加载父伙伴并做数据范围守卫：父伙伴不存在报「伙伴不存在或已删除」，越权抛 403 */
    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    private void validateDecisionRole(String decisionRole) {
        if (StringUtils.isNotBlank(decisionRole) && !PartnerDecisionRoleEnum.isValid(decisionRole)) {
            throw new ServiceException("决策链角色取值非法：" + decisionRole);
        }
    }
}