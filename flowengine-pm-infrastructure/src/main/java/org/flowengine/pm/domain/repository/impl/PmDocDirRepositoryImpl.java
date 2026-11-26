package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDocDirMapper;
import org.flowengine.pm.domain.model.entity.PmDocDir;
import org.flowengine.pm.domain.repository.PmDocDirRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_doc_dir 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDocDirRepositoryImpl implements PmDocDirRepository {

    private final PmDocDirMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmDocDir selectById(Long id) {
        LambdaQueryWrapper<PmDocDir> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocDir::getId, id);
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmDocDir> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDocDir> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocDir::getId, ids);
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmDocDir> selectList(LambdaQueryWrapper<PmDocDir> wrapper) {
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmDocDir> selectPage(IPage<PmDocDir> page, LambdaQueryWrapper<PmDocDir> wrapper) {
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmDocDir> wrapper) {
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmDocDir entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmDocDir patch) {
        LambdaUpdateWrapper<PmDocDir> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocDir::getId, patch.getId());
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmDocDir::getProjectId, patch.getProjectId())
               .set(patch.getParentId() != null, PmDocDir::getParentId, patch.getParentId())
               .set(patch.getName() != null, PmDocDir::getName, patch.getName())
               .set(patch.getSortNo() != null, PmDocDir::getSortNo, patch.getSortNo())
               .set(patch.getReadonlyRole() != null, PmDocDir::getReadonlyRole, patch.getReadonlyRole())
               .set(PmDocDir::getUpdateBy, patch.getUpdateBy())
               .set(PmDocDir::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int updateStructure(Long id, Long parentId, String name, Integer sortNo, String readonlyRole, String updateBy) {
        LambdaUpdateWrapper<PmDocDir> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocDir::getId, id);
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        wrapper.set(PmDocDir::getParentId, parentId)
               .set(PmDocDir::getName, name)
               .set(PmDocDir::getSortNo, sortNo)
               .set(PmDocDir::getReadonlyRole, readonlyRole)
               .set(PmDocDir::getUpdateBy, updateBy)
               .set(PmDocDir::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmDocDir> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmDocDir::getId, ids)
               .eq(PmDocDir::getDelFlag, NOT_DELETED)
               .set(PmDocDir::getDelFlag, DELETED)
               .set(PmDocDir::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmDocDir> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmDocDir> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocDir::getProjectId, projectId);
        wrapper.eq(PmDocDir::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
