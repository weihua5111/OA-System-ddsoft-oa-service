package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.avue.domain.model.entity.AvueFieldRef;
import org.flowengine.avue.domain.repository.AvueFieldRefRepository;
import org.flowengine.infrastructure.avue.mapper.AvueFieldRefMapper;
import org.flowengine.infrastructure.avue.persistence.AvueFieldRefPO;
import org.flowengine.infrastructure.avue.persistence.converter.AvueFieldRefConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 列数据引用仓储实现
 * <p>
 * M4 avue 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经转换器全字段转换，SQL 条件逐字不变；
 * insert 后回写雪花 ID，保持纯化前"实体.id 就地生成"语义。
 */
@RequiredArgsConstructor
@Repository
public class AvueFieldRefRepositoryImpl implements AvueFieldRefRepository {

    private final AvueFieldRefMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<AvueFieldRef> selectByConfigId(String configId) {
        LambdaQueryWrapper<AvueFieldRefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueFieldRefPO::getConfigId, configId)
                .eq(AvueFieldRefPO::getDelFlag, NOT_DELETED);
        return AvueFieldRefConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public AvueFieldRef selectByConfigAndField(String configId, String fieldProp) {
        LambdaQueryWrapper<AvueFieldRefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueFieldRefPO::getConfigId, configId)
                .eq(AvueFieldRefPO::getFieldProp, fieldProp)
                .eq(AvueFieldRefPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return AvueFieldRefConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(AvueFieldRef entity) {
        AvueFieldRefPO po = AvueFieldRefConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(AvueFieldRef entity) {
        return mapper.updateById(AvueFieldRefConverter.toPO(entity));
    }

    @Override
    public int deleteByConfigId(String configId) {
        LambdaUpdateWrapper<AvueFieldRefPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueFieldRefPO::getConfigId, configId)
                .eq(AvueFieldRefPO::getDelFlag, NOT_DELETED)
                .set(AvueFieldRefPO::getDelFlag, DELETED)
                .set(AvueFieldRefPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
