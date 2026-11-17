package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerJointOpportunityCmd;
import org.flowengine.partner.application.service.FePartnerJointOpportunityService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerJointOpportunity;
import org.flowengine.partner.domain.enums.PartnerJointOppStageEnum;
import org.flowengine.partner.domain.query.FePartnerJointOpportunityQuery;
import org.flowengine.partner.domain.repository.FePartnerJointOpportunityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 联合商机快照应用服务实现（契约 05 卷 §5.1 桥接 jointOpp / 附录 A.48，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；partner 为伙伴名称文本、owner 为业务负责人文本。
 * 必填口径按 DDL NN 列（partner/name）；amount 缺省 0、owner/crmOpp 缺省空串；stage 缺省 lead；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerJointOpportunityService")
@RequiredArgsConstructor
public class FePartnerJointOpportunityServiceImpl implements FePartnerJointOpportunityService {

    private final FePartnerJointOpportunityRepository jointOpportunityRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "联合商机不存在或已删除";
    private static final String SCOPE_LABEL = "联合商机";

    @Override
    public PageResult<FePartnerJointOpportunity> page(int pageNum, int pageSize, FePartnerJointOpportunityQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerJointOpportunityQuery q = query == null ? new FePartnerJointOpportunityQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return jointOpportunityRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerJointOpportunity detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerJointOpportunityCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("联合商机信息不能为空");
        }
        requireText(cmd.getPartner(), "伙伴名称为必填项");
        requireText(cmd.getName(), "联合商机名称为必填项");
        String stage = StringUtils.isBlank(cmd.getStage()) ? "lead" : cmd.getStage().trim();
        requireStage(stage);

        FePartnerJointOpportunity entity = new FePartnerJointOpportunity();
        entity.setPartner(cmd.getPartner().trim());
        entity.setName(cmd.getName().trim());
        entity.setStage(stage);
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setOwner(cmd.getOwner() == null ? "" : cmd.getOwner().trim());
        entity.setCrmOpp(cmd.getCrmOpp() == null ? "" : cmd.getCrmOpp().trim());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return jointOpportunityRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerJointOpportunityCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("联合商机 id 不能为空");
        }
        FePartnerJointOpportunity entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartner() != null) {
            requireText(cmd.getPartner(), "伙伴名称为必填项");
            entity.setPartner(cmd.getPartner().trim());
        }
        if (cmd.getName() != null) {
            requireText(cmd.getName(), "联合商机名称为必填项");
            entity.setName(cmd.getName().trim());
        }
        if (cmd.getStage() != null) {
            requireStage(cmd.getStage().trim());
            entity.setStage(cmd.getStage().trim());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getOwner() != null) {
            entity.setOwner(cmd.getOwner().trim());
        }
        if (cmd.getCrmOpp() != null) {
            entity.setCrmOpp(cmd.getCrmOpp().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (jointOpportunityRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的联合商机");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        jointOpportunityRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerJointOpportunity requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("联合商机 id 不能为空");
        }
        FePartnerJointOpportunity entity = jointOpportunityRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireStage(String stage) {
        if (!PartnerJointOppStageEnum.isValid(stage)) {
            throw new ServiceException("联合商机阶段不正确，应为 lead/proposal/negotiation/won/lost");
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

    private void fillOwnerFromLogin(FePartnerJointOpportunity e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerJointOpportunity e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerJointOpportunity e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}