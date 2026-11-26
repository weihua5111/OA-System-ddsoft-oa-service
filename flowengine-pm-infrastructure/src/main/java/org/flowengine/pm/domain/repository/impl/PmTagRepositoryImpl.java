package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTagMapper;
import org.flowengine.pm.domain.model.entity.PmTag;
import org.flowengine.pm.domain.repository.PmTagRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_tag 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTagRepositoryImpl implements PmTagRepository {

    private final PmTagMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmTag selectById(Long id) {
        LambdaQueryWrapper<PmTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTag::getId, id);
        wrapper.eq(PmTag::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmTag> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTag::getId, ids);
        wrapper.eq(PmTag::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmTag> selectList(LambdaQueryWrapper<PmTag> wrapper) {
        wrapper.eq(PmTag::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmTag> selectPage(IPage<PmTag> page, LambdaQueryWrapper<PmTag> wrapper) {
        wrapper.eq(PmTag::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmTag> wrapper) {
        wrapper.eq(PmTag::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmTag entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmTag patch) {
        LambdaUpdateWrapper<PmTag> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTag::getId, patch.getId());
        wrapper.eq(PmTag::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmTag::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmTag::getName, patch.getName())
               .set(patch.getColor() != null, PmTag::getColor, patch.getColor())
               .set(PmTag::getUpdateBy, patch.getUpdateBy())
               .set(PmTag::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTag> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTag::getId, ids)
               .eq(PmTag::getDelFlag, NOT_DELETED)
               .set(PmTag::getDelFlag, DELETED)
               .set(PmTag::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmTag> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTag::getProjectId, projectId);
        wrapper.eq(PmTag::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
