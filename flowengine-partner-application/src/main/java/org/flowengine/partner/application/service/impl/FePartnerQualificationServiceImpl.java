package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerQualificationCmd;
import org.flowengine.partner.application.service.FePartnerQualificationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.enums.PartnerQualificationStatusEnum;
import org.flowengine.partner.domain.query.FePartnerQualificationQuery;
import org.flowengine.partner.domain.repository.FePartnerQualificationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴资质证照应用服务（契约 01 卷资源 qualification，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（资质端口 + 主档端口）。
 *
 * <p><b>归属借父伙伴推导</b>：资质表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 算出可访问伙伴 id 集合后收敛；
 * 单条操作加载父伙伴后走 {@link PartnerScopeGuard#assertScope}，越权抛 403 并留痕。
 *
 * <p><b>partnerId 不可变更</b>：修改以存量记录的 partnerId 为准，资质不允许跨伙伴迁移。
 */
@Slf4j
@Service("partnerQualificationService")
@RequiredArgsConstructor
public class FePartnerQualificationServiceImpl implements FePartnerQualificationService {

    private final FePartnerQualificationRepository qualificationRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "资质不存在或已删除";

    @Override
    public PageResult<FePartnerQualification> page(int pageNum, int pageSize, FePartnerQualificationQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerQualificationQuery effective = query == null ? new FePartnerQualificationQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return qualificationRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerQualification detail(Long id) {
        FePartnerQualification exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerQualificationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("资质信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getQualName())) {
            throw new ServiceException("资质名称不能为空");
        }
        validateStatus(cmd.getStatus());
        assertParentScope(cmd.getPartnerId());

        FePartnerQualification entity = new FePartnerQualification();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setQualType(cmd.getQualType());
        entity.setQualName(cmd.getQualName().trim());
        entity.setCertNo(cmd.getCertNo());
        entity.setIssueOrg(cmd.getIssueOrg());
        entity.setIssueDate(cmd.getIssueDate());
        entity.setExpireDate(cmd.getExpireDate());
        entity.setStatus(StringUtils.isBlank(cmd.getStatus())
                ? PartnerQualificationStatusEnum.VALID.getCode() : cmd.getStatus());
        entity.setFileName(cmd.getFileName());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return qualificationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerQualificationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("资质 id 不能为空");
        }
        FePartnerQualification exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getQualName())) {
            throw new ServiceException("资质名称不能为空");
        }
        validateStatus(cmd.getStatus());
        assertParentScope(exist.getPartnerId());

        exist.setQualType(cmd.getQualType());
        exist.setQualName(cmd.getQualName().trim());
        exist.setCertNo(cmd.getCertNo());
        exist.setIssueOrg(cmd.getIssueOrg());
        exist.setIssueDate(cmd.getIssueDate());
        exist.setExpireDate(cmd.getExpireDate());
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            exist.setStatus(cmd.getStatus());
        }
        exist.setFileName(cmd.getFileName());
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (qualificationRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的资质");
        }
        for (Long id : ids) {
            FePartnerQualification exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        qualificationRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerQualification requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("资质 id 不能为空");
        }
        FePartnerQualification exist = qualificationRepository.selectById(id);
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
        if (StringUtils.isNotBlank(status) && !PartnerQualificationStatusEnum.isValid(status)) {
            throw new ServiceException("资质状态取值非法：" + status);
        }
    }
}
