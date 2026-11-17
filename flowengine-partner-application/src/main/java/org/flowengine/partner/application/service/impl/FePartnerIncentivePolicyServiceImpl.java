package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerIncentivePolicyCmd;
import org.flowengine.partner.application.service.FePartnerIncentivePolicyService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.enums.PartnerIncentiveBaseEnum;
import org.flowengine.partner.domain.enums.PartnerIncentiveCalcEnum;
import org.flowengine.partner.domain.enums.PartnerIncentivePolicyStatusEnum;
import org.flowengine.partner.domain.enums.PartnerIncentiveTypeEnum;
import org.flowengine.partner.domain.query.FePartnerIncentivePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentivePolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 统一激励政策应用服务实现（契约 04 卷专项族 incentive / 附录 A.49，company 档）。
 * 20261116-chenweihua：只注入 Repository 端口；跨分公司统一，无归属列、不做 scope 收敛。
 * 必填口径按 DDL NN 列（type/name/calcType/period）；baseType 缺省 sell_out、partnerScope 缺省 all、
 * status 缺省 draft；四枚举校验；删除软删（计提记录保留，契约 §4.2）。
 * 成功文案：create「激励政策已新增」/ update「政策已保存」由控制器层落。
 */
@Slf4j
@Service("partnerIncentivePolicyService")
@RequiredArgsConstructor
public class FePartnerIncentivePolicyServiceImpl implements FePartnerIncentivePolicyService {

    private final FePartnerIncentivePolicyRepository incentivePolicyRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "激励政策不存在或已删除";

    @Override
    public PageResult<FePartnerIncentivePolicy> page(int pageNum, int pageSize, FePartnerIncentivePolicyQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerIncentivePolicyQuery q = query == null ? new FePartnerIncentivePolicyQuery() : query;
        return incentivePolicyRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerIncentivePolicy detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerIncentivePolicyCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("激励政策信息不能为空");
        }
        requireText(cmd.getType(), "政策类型为必填项");
        requireType(cmd.getType().trim());
        requireText(cmd.getName(), "政策名称为必填项");
        requireText(cmd.getCalcType(), "计算方式为必填项");
        requireCalcType(cmd.getCalcType().trim());
        requireText(cmd.getPeriod(), "计提期间为必填项");
        String baseType = StringUtils.isBlank(cmd.getBaseType()) ? "sell_out" : cmd.getBaseType().trim();
        requireBaseType(baseType);
        String status = StringUtils.isBlank(cmd.getStatus()) ? "draft" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerIncentivePolicy entity = new FePartnerIncentivePolicy();
        entity.setType(cmd.getType().trim());
        entity.setName(cmd.getName().trim());
        entity.setPartnerScope(StringUtils.isBlank(cmd.getPartnerScope()) ? "all" : cmd.getPartnerScope().trim());
        entity.setBaseType(baseType);
        entity.setCalcType(cmd.getCalcType().trim());
        entity.setThreshold(cmd.getThreshold() == null ? BigDecimal.ZERO : cmd.getThreshold());
        entity.setRate(cmd.getRate() == null ? BigDecimal.ZERO : cmd.getRate());
        entity.setTierBonusRate(cmd.getTierBonusRate() == null ? BigDecimal.ZERO : cmd.getTierBonusRate());
        entity.setBonusTierScope(cmd.getBonusTierScope() == null ? "" : cmd.getBonusTierScope().trim());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setStatus(status);
        entity.setBudget(cmd.getBudget() == null ? BigDecimal.ZERO : cmd.getBudget());
        entity.setDesc(cmd.getDesc() == null ? "" : cmd.getDesc());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        stampCreate(entity);
        return incentivePolicyRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerIncentivePolicyCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("激励政策 id 不能为空");
        }
        FePartnerIncentivePolicy entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getType() != null) {
            requireText(cmd.getType(), "政策类型为必填项");
            requireType(cmd.getType().trim());
            entity.setType(cmd.getType().trim());
        }
        if (cmd.getName() != null) {
            requireText(cmd.getName(), "政策名称为必填项");
            entity.setName(cmd.getName().trim());
        }
        if (cmd.getPartnerScope() != null) {
            entity.setPartnerScope(StringUtils.isBlank(cmd.getPartnerScope()) ? "all" : cmd.getPartnerScope().trim());
        }
        if (cmd.getBaseType() != null) {
            requireBaseType(cmd.getBaseType().trim());
            entity.setBaseType(cmd.getBaseType().trim());
        }
        if (cmd.getCalcType() != null) {
            requireText(cmd.getCalcType(), "计算方式为必填项");
            requireCalcType(cmd.getCalcType().trim());
            entity.setCalcType(cmd.getCalcType().trim());
        }
        if (cmd.getThreshold() != null) {
            entity.setThreshold(cmd.getThreshold());
        }
        if (cmd.getRate() != null) {
            entity.setRate(cmd.getRate());
        }
        if (cmd.getTierBonusRate() != null) {
            entity.setTierBonusRate(cmd.getTierBonusRate());
        }
        if (cmd.getBonusTierScope() != null) {
            entity.setBonusTierScope(cmd.getBonusTierScope().trim());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "计提期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getBudget() != null) {
            entity.setBudget(cmd.getBudget());
        }
        if (cmd.getDesc() != null) {
            entity.setDesc(cmd.getDesc());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (incentivePolicyRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的激励政策");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        incentivePolicyRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerIncentivePolicy requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("激励政策 id 不能为空");
        }
        FePartnerIncentivePolicy entity = incentivePolicyRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return entity;
    }

    private void requireType(String type) {
        if (!PartnerIncentiveTypeEnum.isValid(type)) {
            throw new ServiceException("激励政策类型不正确，应为 rebate/mdf/spif/ship_debit/price_protection");
        }
    }

    private void requireCalcType(String calcType) {
        if (!PartnerIncentiveCalcEnum.isValid(calcType)) {
            throw new ServiceException("计算方式不正确，应为 amount/qty/tier/achievement");
        }
    }

    private void requireBaseType(String baseType) {
        if (!PartnerIncentiveBaseEnum.isValid(baseType)) {
            throw new ServiceException("计提基准不正确，应为 sell_in/sell_out");
        }
    }

    private void requireStatus(String status) {
        if (!PartnerIncentivePolicyStatusEnum.isValid(status)) {
            throw new ServiceException("激励政策状态不正确，应为 draft/active/paused/expired");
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

    private void stampCreate(FePartnerIncentivePolicy e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerIncentivePolicy e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}