package org.flowengine.appbusiness.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.business.domain.repository.BusinessAuditRepository;
import org.flowengine.appbusiness.persistence.mapper.FeBusinessAuditConfigMapper;
import org.flowengine.business.domain.po.FeBusinessAuditConfigPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 业务审核配置仓储实现（Infrastructure 层）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class BusinessAuditRepositoryImpl implements BusinessAuditRepository {

    private final FeBusinessAuditConfigMapper auditConfigMapper;

    @Override
    public IPage<FeBusinessAuditConfigPO> selectPage(Page<FeBusinessAuditConfigPO> page, Long businessId) {
        return auditConfigMapper.selectAuditConfigPage(page, businessId);
    }

    @Override
    public FeBusinessAuditConfigPO selectById(Long id) {
        return auditConfigMapper.selectAuditConfigById(id);
    }

    @Override
    public FeBusinessAuditConfigPO selectByBusiness(Long businessId, String businessType) {
        return auditConfigMapper.selectAuditConfigByBusiness(businessId, businessType);
    }

    @Override
    public Integer selectCountByBusinessId(Long businessId) {
        return auditConfigMapper.selectAuditConfigCountByBusinessId(businessId);
    }

    @Override
    public List<FeBusinessAuditConfigPO> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return auditConfigMapper.selectList(
            new LambdaQueryWrapper<FeBusinessAuditConfigPO>()
                .in(FeBusinessAuditConfigPO::getId, ids)
        );
    }

    @Override
    public void insert(FeBusinessAuditConfigPO po) {
        auditConfigMapper.insert(po);
    }

    @Override
    public void updateById(FeBusinessAuditConfigPO po) {
        auditConfigMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        auditConfigMapper.deleteById(id);
    }
}
