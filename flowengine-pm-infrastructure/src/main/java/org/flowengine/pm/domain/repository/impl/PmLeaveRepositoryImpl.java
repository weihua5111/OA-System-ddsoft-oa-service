package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmLeaveMapper;
import org.flowengine.pm.domain.model.entity.PmLeave;
import org.flowengine.pm.domain.repository.PmLeaveRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_leave 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmLeaveRepositoryImpl implements PmLeaveRepository {

    private final PmLeaveMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmLeave selectById(Long id) {
        LambdaQueryWrapper<PmLeave> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmLeave::getId, id);
        wrapper.eq(PmLeave::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmLeave> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmLeave> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmLeave::getId, ids);
        wrapper.eq(PmLeave::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmLeave> selectList(LambdaQueryWrapper<PmLeave> wrapper) {
        wrapper.eq(PmLeave::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmLeave> selectPage(IPage<PmLeave> page, LambdaQueryWrapper<PmLeave> wrapper) {
        wrapper.eq(PmLeave::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmLeave> wrapper) {
        wrapper.eq(PmLeave::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmLeave entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmLeave patch) {
        LambdaUpdateWrapper<PmLeave> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmLeave::getId, patch.getId());
        wrapper.eq(PmLeave::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmLeave::getUserId, patch.getUserId())
               .set(patch.getLeaveDate() != null, PmLeave::getLeaveDate, patch.getLeaveDate())
               .set(patch.getHours() != null, PmLeave::getHours, patch.getHours())
               .set(patch.getReason() != null, PmLeave::getReason, patch.getReason())
               .set(PmLeave::getUpdateBy, patch.getUpdateBy())
               .set(PmLeave::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmLeave> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmLeave::getId, ids)
               .eq(PmLeave::getDelFlag, NOT_DELETED)
               .set(PmLeave::getDelFlag, DELETED)
               .set(PmLeave::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
