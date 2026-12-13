package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTagMapper;
import org.flowengine.infrastructure.pm.persistence.PmTagPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmTagConverter;
import org.flowengine.pm.domain.model.entity.PmTag;
import org.flowengine.pm.domain.repository.PmTagRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_tag 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTagRepositoryImpl implements PmTagRepository {

    private final PmTagMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmTag selectById(Long id) {
        LambdaQueryWrapper<PmTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTagPO::getId, id);
        wrapper.eq(PmTagPO::getDelFlag, NOT_DELETED);
        return PmTagConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmTag> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTagPO::getId, ids);
        wrapper.eq(PmTagPO::getDelFlag, NOT_DELETED);
        return PmTagConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmTag entity) {
        PmTagPO po = PmTagConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmTag patch) {
        LambdaUpdateWrapper<PmTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTagPO::getId, patch.getId());
        wrapper.eq(PmTagPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmTagPO::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmTagPO::getName, patch.getName())
               .set(patch.getColor() != null, PmTagPO::getColor, patch.getColor())
               .set(PmTagPO::getUpdateBy, patch.getUpdateBy())
               .set(PmTagPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTagPO::getId, ids)
               .eq(PmTagPO::getDelFlag, NOT_DELETED)
               .set(PmTagPO::getDelFlag, DELETED)
               .set(PmTagPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmTag> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTagPO::getProjectId, projectId);
        wrapper.eq(PmTagPO::getDelFlag, NOT_DELETED);
        return PmTagConverter.toDomainList(mapper.selectList(wrapper));
    }
}
