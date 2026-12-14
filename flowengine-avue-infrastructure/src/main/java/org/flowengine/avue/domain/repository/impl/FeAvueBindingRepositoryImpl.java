package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.avue.domain.repository.FeAvueBindingRepository;
import org.flowengine.infrastructure.avue.mapper.FeAvueBindingMapper;
import org.flowengine.infrastructure.avue.persistence.FeAvueBindingPO;
import org.flowengine.infrastructure.avue.persistence.converter.FeAvueBindingConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 绑定关系仓储实现
 * <p>
 * 与 AvueConfigRepositoryImpl 同一套约定：显式 del_flag 条件、显式逻辑删除，
 * 不依赖 MyBatis-Plus 的 @TableLogic 自动拦截。
 * <p>
 * M4 avue 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经转换器全字段转换，SQL 条件逐字不变；
 * insert 后回写雪花 ID，保持纯化前"实体.id 就地生成"语义。
 */
@RequiredArgsConstructor
@Repository
public class FeAvueBindingRepositoryImpl implements FeAvueBindingRepository {

    private final FeAvueBindingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeAvueBinding selectByConfigId(String configId) {
        LambdaQueryWrapper<FeAvueBindingPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeAvueBindingPO::getConfigId, configId)
                .eq(FeAvueBindingPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeAvueBindingConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeAvueBinding selectByFormId(String formId) {
        LambdaQueryWrapper<FeAvueBindingPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeAvueBindingPO::getFormId, formId)
                .eq(FeAvueBindingPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeAvueBindingPO::getUpdateTime)
                .last("LIMIT 1");
        return FeAvueBindingConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeAvueBinding entity) {
        FeAvueBindingPO po = FeAvueBindingConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(FeAvueBinding entity) {
        return mapper.updateById(FeAvueBindingConverter.toPO(entity));
    }

    @Override
    public int deleteByConfigId(String configId) {
        LambdaUpdateWrapper<FeAvueBindingPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeAvueBindingPO::getConfigId, configId)
                .eq(FeAvueBindingPO::getDelFlag, NOT_DELETED)
                .set(FeAvueBindingPO::getDelFlag, DELETED)
                .set(FeAvueBindingPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
