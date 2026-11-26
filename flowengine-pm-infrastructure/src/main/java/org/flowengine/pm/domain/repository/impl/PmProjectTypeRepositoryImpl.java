package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmProjectTypeMapper;
import org.flowengine.pm.domain.model.entity.PmProjectType;
import org.flowengine.pm.domain.repository.PmProjectTypeRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_project_type 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmProjectTypeRepositoryImpl implements PmProjectTypeRepository {

    private final PmProjectTypeMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmProjectType selectById(Long id) {
        LambdaQueryWrapper<PmProjectType> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProjectType::getId, id);
        wrapper.eq(PmProjectType::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmProjectType> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmProjectType> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmProjectType::getId, ids);
        wrapper.eq(PmProjectType::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmProjectType> selectList(LambdaQueryWrapper<PmProjectType> wrapper) {
        wrapper.eq(PmProjectType::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmProjectType> selectPage(IPage<PmProjectType> page, LambdaQueryWrapper<PmProjectType> wrapper) {
        wrapper.eq(PmProjectType::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmProjectType> wrapper) {
        wrapper.eq(PmProjectType::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmProjectType entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmProjectType patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmProjectType> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmProjectType::getId, patch.getId());
        wrapper.eq(PmProjectType::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmProjectType::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getTypeCode() != null, PmProjectType::getTypeCode, patch.getTypeCode())
               .set(patch.getName() != null, PmProjectType::getName, patch.getName())
               .set(patch.getIcon() != null, PmProjectType::getIcon, patch.getIcon())
               .set(patch.getDescription() != null, PmProjectType::getDescription, patch.getDescription())
               .set(patch.getConfigJson() != null, PmProjectType::getConfigJson, patch.getConfigJson())
               .set(patch.getStatus() != null, PmProjectType::getStatus, patch.getStatus())
               .set(patch.getIsBuiltin() != null, PmProjectType::getIsBuiltin, patch.getIsBuiltin())
               .set(PmProjectType::getUpdateBy, patch.getUpdateBy())
               .set(PmProjectType::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmProjectType> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmProjectType::getId, ids)
               .eq(PmProjectType::getDelFlag, NOT_DELETED)
               .set(PmProjectType::getDelFlag, DELETED)
               .set(PmProjectType::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
