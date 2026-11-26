package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTaskUserMapper;
import org.flowengine.pm.domain.model.entity.PmTaskUser;
import org.flowengine.pm.domain.repository.PmTaskUserRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_task_user 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTaskUserRepositoryImpl implements PmTaskUserRepository {

    private final PmTaskUserMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmTaskUser selectById(Long id) {
        LambdaQueryWrapper<PmTaskUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskUser::getId, id);
        wrapper.eq(PmTaskUser::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmTaskUser> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTaskUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTaskUser::getId, ids);
        wrapper.eq(PmTaskUser::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmTaskUser> selectList(LambdaQueryWrapper<PmTaskUser> wrapper) {
        wrapper.eq(PmTaskUser::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmTaskUser> selectPage(IPage<PmTaskUser> page, LambdaQueryWrapper<PmTaskUser> wrapper) {
        wrapper.eq(PmTaskUser::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmTaskUser> wrapper) {
        wrapper.eq(PmTaskUser::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmTaskUser entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmTaskUser patch) {
        LambdaUpdateWrapper<PmTaskUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTaskUser::getId, patch.getId());
        wrapper.eq(PmTaskUser::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getTaskId() != null, PmTaskUser::getTaskId, patch.getTaskId())
               .set(patch.getUserId() != null, PmTaskUser::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmTaskUser::getUserName, patch.getUserName())
               .set(patch.getKind() != null, PmTaskUser::getKind, patch.getKind())
               .set(PmTaskUser::getUpdateBy, patch.getUpdateBy())
               .set(PmTaskUser::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTaskUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTaskUser::getId, ids)
               .eq(PmTaskUser::getDelFlag, NOT_DELETED)
               .set(PmTaskUser::getDelFlag, DELETED)
               .set(PmTaskUser::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
