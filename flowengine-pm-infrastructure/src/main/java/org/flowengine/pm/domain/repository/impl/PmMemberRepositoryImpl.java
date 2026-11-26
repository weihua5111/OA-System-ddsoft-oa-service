package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmMemberMapper;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_member 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmMemberRepositoryImpl implements PmMemberRepository {

    private final PmMemberMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmMember selectById(Long id) {
        LambdaQueryWrapper<PmMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmMember::getId, id);
        wrapper.eq(PmMember::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmMember> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmMember::getId, ids);
        wrapper.eq(PmMember::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmMember> selectList(LambdaQueryWrapper<PmMember> wrapper) {
        wrapper.eq(PmMember::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmMember> selectPage(IPage<PmMember> page, LambdaQueryWrapper<PmMember> wrapper) {
        wrapper.eq(PmMember::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmMember> wrapper) {
        wrapper.eq(PmMember::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmMember entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmMember patch) {
        LambdaUpdateWrapper<PmMember> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmMember::getId, patch.getId());
        wrapper.eq(PmMember::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmMember::getProjectId, patch.getProjectId())
               .set(patch.getUserId() != null, PmMember::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmMember::getUserName, patch.getUserName())
               .set(patch.getRoleCode() != null, PmMember::getRoleCode, patch.getRoleCode())
               .set(patch.getAllocation() != null, PmMember::getAllocation, patch.getAllocation())
               .set(patch.getJoinedAt() != null, PmMember::getJoinedAt, patch.getJoinedAt())
               .set(PmMember::getUpdateBy, patch.getUpdateBy())
               .set(PmMember::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmMember> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmMember::getId, ids)
               .eq(PmMember::getDelFlag, NOT_DELETED)
               .set(PmMember::getDelFlag, DELETED)
               .set(PmMember::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmMember> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmMember::getProjectId, projectId);
        wrapper.eq(PmMember::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
