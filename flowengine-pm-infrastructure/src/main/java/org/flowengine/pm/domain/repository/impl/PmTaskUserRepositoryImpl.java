package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTaskUserMapper;
import org.flowengine.infrastructure.pm.persistence.PmTaskUserPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmTaskUserConverter;
import org.flowengine.pm.domain.model.entity.PmTaskUser;
import org.flowengine.pm.domain.repository.PmTaskUserRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_task_user 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTaskUserRepositoryImpl implements PmTaskUserRepository {

    private final PmTaskUserMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmTaskUser selectById(Long id) {
        LambdaQueryWrapper<PmTaskUserPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskUserPO::getId, id);
        wrapper.eq(PmTaskUserPO::getDelFlag, NOT_DELETED);
        return PmTaskUserConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmTaskUser> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTaskUserPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTaskUserPO::getId, ids);
        wrapper.eq(PmTaskUserPO::getDelFlag, NOT_DELETED);
        return PmTaskUserConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmTaskUser> selectByTaskId(Long taskId) {
        LambdaQueryWrapper<PmTaskUserPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskUserPO::getTaskId, taskId);
        wrapper.eq(PmTaskUserPO::getDelFlag, NOT_DELETED);
        return PmTaskUserConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmTaskUser> selectByTaskIds(List<Long> taskIds) {
        LambdaQueryWrapper<PmTaskUserPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTaskUserPO::getTaskId, taskIds);
        wrapper.eq(PmTaskUserPO::getDelFlag, NOT_DELETED);
        return PmTaskUserConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByTaskIdAndUserIdAndKind(Long taskId, Long userId, String kind) {
        LambdaQueryWrapper<PmTaskUserPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskUserPO::getTaskId, taskId).eq(PmTaskUserPO::getUserId, userId).eq(PmTaskUserPO::getKind, kind);
        wrapper.eq(PmTaskUserPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmTaskUser entity) {
        PmTaskUserPO po = PmTaskUserConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmTaskUser patch) {
        LambdaUpdateWrapper<PmTaskUserPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTaskUserPO::getId, patch.getId());
        wrapper.eq(PmTaskUserPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getTaskId() != null, PmTaskUserPO::getTaskId, patch.getTaskId())
               .set(patch.getUserId() != null, PmTaskUserPO::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmTaskUserPO::getUserName, patch.getUserName())
               .set(patch.getKind() != null, PmTaskUserPO::getKind, patch.getKind())
               .set(PmTaskUserPO::getUpdateBy, patch.getUpdateBy())
               .set(PmTaskUserPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTaskUserPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTaskUserPO::getId, ids)
               .eq(PmTaskUserPO::getDelFlag, NOT_DELETED)
               .set(PmTaskUserPO::getDelFlag, DELETED)
               .set(PmTaskUserPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
