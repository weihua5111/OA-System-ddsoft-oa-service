package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.common.core.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmProjectTypeMapper;
import org.flowengine.infrastructure.pm.persistence.PmProjectTypePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmProjectTypeConverter;
import org.flowengine.pm.domain.model.entity.PmProjectType;
import org.flowengine.pm.domain.repository.PmProjectTypeRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_project_type 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmProjectTypeRepositoryImpl implements PmProjectTypeRepository {

    private final PmProjectTypeMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmProjectType selectById(Long id) {
        LambdaQueryWrapper<PmProjectTypePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProjectTypePO::getId, id);
        wrapper.eq(PmProjectTypePO::getDelFlag, NOT_DELETED);
        return PmProjectTypeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmProjectType> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmProjectTypePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmProjectTypePO::getId, ids);
        wrapper.eq(PmProjectTypePO::getDelFlag, NOT_DELETED);
        return PmProjectTypeConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmProjectType> selectSummaryList(String name, String status) {
        LambdaQueryWrapper<PmProjectTypePO> wrapper = new LambdaQueryWrapper<>();
        // 列表不带 config_json 大字段（投影列集与纯化前逐字一致）
        wrapper.select(PmProjectTypePO::getId, PmProjectTypePO::getTypeCode, PmProjectTypePO::getName,
                PmProjectTypePO::getIcon, PmProjectTypePO::getDescription, PmProjectTypePO::getVersion,
                PmProjectTypePO::getStatus, PmProjectTypePO::getIsBuiltin, PmProjectTypePO::getCreateTime);
        wrapper.like(StringUtils.isNotBlank(name), PmProjectTypePO::getName, name);
        wrapper.eq(StringUtils.isNotBlank(status), PmProjectTypePO::getStatus, status);
        wrapper.orderByDesc(PmProjectTypePO::getIsBuiltin).orderByAsc(PmProjectTypePO::getCreateTime);
        wrapper.eq(PmProjectTypePO::getDelFlag, NOT_DELETED);
        return PmProjectTypeConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByTypeCode(String typeCode) {
        LambdaQueryWrapper<PmProjectTypePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProjectTypePO::getTypeCode, typeCode);
        wrapper.eq(PmProjectTypePO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmProjectType entity) {
        PmProjectTypePO po = PmProjectTypeConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmProjectType patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmProjectTypePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmProjectTypePO::getId, patch.getId());
        wrapper.eq(PmProjectTypePO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmProjectTypePO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getTypeCode() != null, PmProjectTypePO::getTypeCode, patch.getTypeCode())
               .set(patch.getName() != null, PmProjectTypePO::getName, patch.getName())
               .set(patch.getIcon() != null, PmProjectTypePO::getIcon, patch.getIcon())
               .set(patch.getDescription() != null, PmProjectTypePO::getDescription, patch.getDescription())
               .set(patch.getConfigJson() != null, PmProjectTypePO::getConfigJson, patch.getConfigJson())
               .set(patch.getStatus() != null, PmProjectTypePO::getStatus, patch.getStatus())
               .set(patch.getIsBuiltin() != null, PmProjectTypePO::getIsBuiltin, patch.getIsBuiltin())
               .set(PmProjectTypePO::getUpdateBy, patch.getUpdateBy())
               .set(PmProjectTypePO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmProjectTypePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmProjectTypePO::getId, ids)
               .eq(PmProjectTypePO::getDelFlag, NOT_DELETED)
               .set(PmProjectTypePO::getDelFlag, DELETED)
               .set(PmProjectTypePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
