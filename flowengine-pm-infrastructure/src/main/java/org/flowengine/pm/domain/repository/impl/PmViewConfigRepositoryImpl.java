package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmViewConfigMapper;
import org.flowengine.infrastructure.pm.persistence.PmViewConfigPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmViewConfigConverter;
import org.flowengine.pm.domain.model.entity.PmViewConfig;
import org.flowengine.pm.domain.repository.PmViewConfigRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_view_config 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmViewConfigRepositoryImpl implements PmViewConfigRepository {

    private final PmViewConfigMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmViewConfig selectById(Long id) {
        LambdaQueryWrapper<PmViewConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmViewConfigPO::getId, id);
        wrapper.eq(PmViewConfigPO::getDelFlag, NOT_DELETED);
        return PmViewConfigConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmViewConfig> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmViewConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmViewConfigPO::getId, ids);
        wrapper.eq(PmViewConfigPO::getDelFlag, NOT_DELETED);
        return PmViewConfigConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmViewConfig entity) {
        PmViewConfigPO po = PmViewConfigConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmViewConfig patch) {
        LambdaUpdateWrapper<PmViewConfigPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmViewConfigPO::getId, patch.getId());
        wrapper.eq(PmViewConfigPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmViewConfigPO::getProjectId, patch.getProjectId())
               .set(patch.getUserId() != null, PmViewConfigPO::getUserId, patch.getUserId())
               .set(patch.getViewType() != null, PmViewConfigPO::getViewType, patch.getViewType())
               .set(patch.getName() != null, PmViewConfigPO::getName, patch.getName())
               .set(patch.getScope() != null, PmViewConfigPO::getScope, patch.getScope())
               .set(patch.getConfigJson() != null, PmViewConfigPO::getConfigJson, patch.getConfigJson())
               .set(PmViewConfigPO::getUpdateBy, patch.getUpdateBy())
               .set(PmViewConfigPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmViewConfigPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmViewConfigPO::getId, ids)
               .eq(PmViewConfigPO::getDelFlag, NOT_DELETED)
               .set(PmViewConfigPO::getDelFlag, DELETED)
               .set(PmViewConfigPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmViewConfig> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmViewConfigPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmViewConfigPO::getProjectId, projectId);
        wrapper.eq(PmViewConfigPO::getDelFlag, NOT_DELETED);
        return PmViewConfigConverter.toDomainList(mapper.selectList(wrapper));
    }
}
