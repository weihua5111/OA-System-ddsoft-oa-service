package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmProgramMapper;
import org.flowengine.pm.domain.model.entity.PmProgram;
import org.flowengine.pm.domain.repository.PmProgramRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_program 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmProgramRepositoryImpl implements PmProgramRepository {

    private final PmProgramMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmProgram selectById(Long id) {
        LambdaQueryWrapper<PmProgram> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProgram::getId, id);
        wrapper.eq(PmProgram::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmProgram> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmProgram> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmProgram::getId, ids);
        wrapper.eq(PmProgram::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmProgram> selectList(LambdaQueryWrapper<PmProgram> wrapper) {
        wrapper.eq(PmProgram::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmProgram> selectPage(IPage<PmProgram> page, LambdaQueryWrapper<PmProgram> wrapper) {
        wrapper.eq(PmProgram::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmProgram> wrapper) {
        wrapper.eq(PmProgram::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmProgram entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmProgram patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmProgram> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmProgram::getId, patch.getId());
        wrapper.eq(PmProgram::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmProgram::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProgramCode() != null, PmProgram::getProgramCode, patch.getProgramCode())
               .set(patch.getName() != null, PmProgram::getName, patch.getName())
               .set(patch.getParentId() != null, PmProgram::getParentId, patch.getParentId())
               .set(patch.getOwnerId() != null, PmProgram::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmProgram::getOwnerName, patch.getOwnerName())
               .set(patch.getDescription() != null, PmProgram::getDescription, patch.getDescription())
               .set(patch.getStatus() != null, PmProgram::getStatus, patch.getStatus())
               .set(patch.getSortNo() != null, PmProgram::getSortNo, patch.getSortNo())
               .set(PmProgram::getUpdateBy, patch.getUpdateBy())
               .set(PmProgram::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmProgram> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmProgram::getId, ids)
               .eq(PmProgram::getDelFlag, NOT_DELETED)
               .set(PmProgram::getDelFlag, DELETED)
               .set(PmProgram::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
