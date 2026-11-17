package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerRebatePolicyCmd;
import org.flowengine.partner.application.service.FePartnerRebatePolicyService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebatePolicy;
import org.flowengine.partner.domain.enums.PartnerRebatePolicyStatusEnum;
import org.flowengine.partner.domain.query.FePartnerRebatePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerRebatePolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 返利政策应用服务实现（契约 04 卷通用资源 rebatePolicy / 附录 A.37，company 档）。
 * 20261116-chenweihua：只注入 Repository 端口；跨分公司统一，无归属列、不做 scope 收敛。
 * 必填口径按 DDL NN 列（name/type/tiers/period）；status 缺省 draft；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerRebatePolicyService")
@RequiredArgsConstructor
public class FePartnerRebatePolicyServiceImpl implements FePartnerRebatePolicyService {

    private final FePartnerRebatePolicyRepository rebatePolicyRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "返利政策不存在或已删除";

    @Override
    public PageResult<FePartnerRebatePolicy> page(int pageNum, int pageSize, FePartnerRebatePolicyQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerRebatePolicyQuery q = query == null ? new FePartnerRebatePolicyQuery() : query;
        return rebatePolicyRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerRebatePolicy detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerRebatePolicyCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("返利政策信息不能为空");
        }
        requireText(cmd.getName(), "政策名称为必填项");
        requireText(cmd.getType(), "政策类型为必填项");
        requireText(cmd.getTiers(), "档位描述为必填项");
        requireText(cmd.getPeriod(), "适用期间为必填项");
        String status = StringUtils.isBlank(cmd.getStatus()) ? "draft" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerRebatePolicy entity = new FePartnerRebatePolicy();
        entity.setName(cmd.getName().trim());
        entity.setType(cmd.getType().trim());
        entity.setTiers(cmd.getTiers().trim());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        stampCreate(entity);
        return rebatePolicyRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerRebatePolicyCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("返利政策 id 不能为空");
        }
        FePartnerRebatePolicy entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getName() != null) {
            requireText(cmd.getName(), "政策名称为必填项");
            entity.setName(cmd.getName().trim());
        }
        if (cmd.getType() != null) {
            requireText(cmd.getType(), "政策类型为必填项");
            entity.setType(cmd.getType().trim());
        }
        if (cmd.getTiers() != null) {
            requireText(cmd.getTiers(), "档位描述为必填项");
            entity.setTiers(cmd.getTiers().trim());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "适用期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (rebatePolicyRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的返利政策");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        rebatePolicyRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerRebatePolicy requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("返利政策 id 不能为空");
        }
        FePartnerRebatePolicy entity = rebatePolicyRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return entity;
    }

    private void requireStatus(String status) {
        if (!PartnerRebatePolicyStatusEnum.isValid(status)) {
            throw new ServiceException("返利政策状态不正确，应为 active/draft");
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

    private void stampCreate(FePartnerRebatePolicy e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerRebatePolicy e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}