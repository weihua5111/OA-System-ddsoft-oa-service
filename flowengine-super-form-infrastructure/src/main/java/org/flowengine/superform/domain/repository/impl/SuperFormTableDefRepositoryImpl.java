package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormTableDefMapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormTableDefPO;
import org.flowengine.infrastructure.superform.persistence.converter.SuperFormTableDefConverter;
import org.flowengine.superform.domain.model.entity.SuperFormTableDef;
import org.flowengine.superform.domain.repository.SuperFormTableDefRepository;
import org.springframework.stereotype.Repository;

/**
 * 超级表格定义仓储实现（DDD Infrastructure 层）
 * <p>
 * 新增超级表格定义仓储实现。M4 super-form 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经
 * 转换器全字段转换，SQL 条件逐字不变；insert 后回写雪花 ID（id 由应用层预生成，值不变）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormTableDefRepositoryImpl implements SuperFormTableDefRepository {

    private final SuperFormTableDefMapper superFormTableDefMapper;

    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public SuperFormTableDef selectByConfigId(Long configId) {
        LambdaQueryWrapper<SuperFormTableDefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormTableDefPO::getConfigId, configId)
               .eq(SuperFormTableDefPO::getDelFlag, NOT_DELETED);
        return SuperFormTableDefConverter.toDomain(superFormTableDefMapper.selectOne(wrapper));
    }

    @Override
    public int insert(SuperFormTableDef entity) {
        SuperFormTableDefPO po = SuperFormTableDefConverter.toPO(entity);
        int rows = superFormTableDefMapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(SuperFormTableDef entity) {
        return superFormTableDefMapper.updateById(SuperFormTableDefConverter.toPO(entity));
    }
}
