package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.entity.PmRate;
import org.flowengine.pm.domain.repository.PmRateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 费率价目表应用服务（20261127-chenweihua，契约 05 §12）
 * <p>
 * 系统级 CRUD（pm:rate:*，无项目上下文）；工时审批归集成本时按 人 &gt; 角色 &gt; 0 取价。
 */
@Service
@RequiredArgsConstructor
public class PmRateApplicationService {

    private final PmRateRepository rateRepository;

    public List<PmRate> list() {
        LambdaQueryWrapper<PmRate> w = new LambdaQueryWrapper<>();
        w.orderByDesc(PmRate::getEffectiveFrom).orderByDesc(PmRate::getCreateTime);
        return rateRepository.selectList(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmRate entity) {
        validate(entity.getUserId(), entity.getRoleCode(), entity.getRate());
        if (entity.getEffectiveFrom() == null) {
            throw new ServiceException("生效日期不能为空");
        }
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        rateRepository.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmRate entity) {
        PmRate existing = rateRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("费率不存在或已被删除");
        }
        // patch 语义：null 保留原值，校验合并后的最终态
        Long userId = entity.getUserId() != null ? entity.getUserId() : existing.getUserId();
        String roleCode = entity.getRoleCode() != null ? entity.getRoleCode() : existing.getRoleCode();
        BigDecimal rate = entity.getRate() != null ? entity.getRate() : existing.getRate();
        validate(userId, roleCode, rate);
        PmRate patch = new PmRate();
        patch.setId(existing.getId());
        patch.setUserId(entity.getUserId());
        patch.setUserName(entity.getUserName());
        patch.setRoleCode(entity.getRoleCode());
        patch.setRate(entity.getRate());
        patch.setEffectiveFrom(entity.getEffectiveFrom());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        return rateRepository.updateById(patch);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的费率");
        }
        rateRepository.deleteByIds(ids);
    }

    private void validate(Long userId, String roleCode, BigDecimal rate) {
        if (userId == null && (roleCode == null || roleCode.isBlank())) {
            throw new ServiceException("人员与角色至少填写一项");
        }
        if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("费率必须大于 0");
        }
    }
}