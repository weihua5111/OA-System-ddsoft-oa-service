package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerCertificationCmd;
import org.flowengine.partner.application.service.FePartnerCertificationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCertification;
import org.flowengine.partner.domain.enums.PartnerCertStatusEnum;
import org.flowengine.partner.domain.query.FePartnerCertificationQuery;
import org.flowengine.partner.domain.repository.FePartnerCertificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 认证快照应用服务实现（契约 05 卷 §5.1 桥接 certification / 附录 A.43，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；partner 为伙伴名称文本、level 为等级自由文本。
 * 必填口径按 DDL NN 列（partner/level）；validTo 可空；status 缺省 active；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerCertificationService")
@RequiredArgsConstructor
public class FePartnerCertificationServiceImpl implements FePartnerCertificationService {

    private final FePartnerCertificationRepository certificationRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "认证快照不存在或已删除";
    private static final String SCOPE_LABEL = "认证快照";

    @Override
    public PageResult<FePartnerCertification> page(int pageNum, int pageSize, FePartnerCertificationQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerCertificationQuery q = query == null ? new FePartnerCertificationQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return certificationRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerCertification detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerCertificationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("认证快照信息不能为空");
        }
        requireText(cmd.getPartner(), "伙伴名称为必填项");
        requireText(cmd.getLevel(), "认证等级为必填项");
        String status = StringUtils.isBlank(cmd.getStatus()) ? "active" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerCertification entity = new FePartnerCertification();
        entity.setPartner(cmd.getPartner().trim());
        entity.setLevel(cmd.getLevel().trim());
        entity.setValidTo(cmd.getValidTo());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return certificationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerCertificationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("认证快照 id 不能为空");
        }
        FePartnerCertification entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartner() != null) {
            requireText(cmd.getPartner(), "伙伴名称为必填项");
            entity.setPartner(cmd.getPartner().trim());
        }
        if (cmd.getLevel() != null) {
            requireText(cmd.getLevel(), "认证等级为必填项");
            entity.setLevel(cmd.getLevel().trim());
        }
        if (cmd.getValidTo() != null) {
            entity.setValidTo(cmd.getValidTo());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (certificationRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的认证快照");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        certificationRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerCertification requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("认证快照 id 不能为空");
        }
        FePartnerCertification entity = certificationRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireStatus(String status) {
        if (!PartnerCertStatusEnum.isValid(status)) {
            throw new ServiceException("认证状态不正确，应为 active/expiring/expired");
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

    private void fillOwnerFromLogin(FePartnerCertification e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerCertification e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerCertification e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}