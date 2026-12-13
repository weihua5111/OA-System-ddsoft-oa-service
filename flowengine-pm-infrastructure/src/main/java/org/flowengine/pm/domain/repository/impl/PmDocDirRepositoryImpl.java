package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDocDirMapper;
import org.flowengine.infrastructure.pm.persistence.PmDocDirPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmDocDirConverter;
import org.flowengine.pm.domain.model.entity.PmDocDir;
import org.flowengine.pm.domain.repository.PmDocDirRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_doc_dir 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDocDirRepositoryImpl implements PmDocDirRepository {

    private final PmDocDirMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmDocDir selectById(Long id) {
        LambdaQueryWrapper<PmDocDirPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocDirPO::getId, id);
        wrapper.eq(PmDocDirPO::getDelFlag, NOT_DELETED);
        return PmDocDirConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmDocDir> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDocDirPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocDirPO::getId, ids);
        wrapper.eq(PmDocDirPO::getDelFlag, NOT_DELETED);
        return PmDocDirConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByParentIds(List<Long> parentIds) {
        LambdaQueryWrapper<PmDocDirPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDocDirPO::getParentId, parentIds);
        wrapper.eq(PmDocDirPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmDocDir entity) {
        PmDocDirPO po = PmDocDirConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmDocDir patch) {
        LambdaUpdateWrapper<PmDocDirPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocDirPO::getId, patch.getId());
        wrapper.eq(PmDocDirPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmDocDirPO::getProjectId, patch.getProjectId())
               .set(patch.getParentId() != null, PmDocDirPO::getParentId, patch.getParentId())
               .set(patch.getName() != null, PmDocDirPO::getName, patch.getName())
               .set(patch.getSortNo() != null, PmDocDirPO::getSortNo, patch.getSortNo())
               .set(patch.getReadonlyRole() != null, PmDocDirPO::getReadonlyRole, patch.getReadonlyRole())
               .set(PmDocDirPO::getUpdateBy, patch.getUpdateBy())
               .set(PmDocDirPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int updateStructure(Long id, Long parentId, String name, Integer sortNo, String readonlyRole, String updateBy) {
        LambdaUpdateWrapper<PmDocDirPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDocDirPO::getId, id);
        wrapper.eq(PmDocDirPO::getDelFlag, NOT_DELETED);
        wrapper.set(PmDocDirPO::getParentId, parentId)
               .set(PmDocDirPO::getName, name)
               .set(PmDocDirPO::getSortNo, sortNo)
               .set(PmDocDirPO::getReadonlyRole, readonlyRole)
               .set(PmDocDirPO::getUpdateBy, updateBy)
               .set(PmDocDirPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmDocDirPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmDocDirPO::getId, ids)
               .eq(PmDocDirPO::getDelFlag, NOT_DELETED)
               .set(PmDocDirPO::getDelFlag, DELETED)
               .set(PmDocDirPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmDocDir> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmDocDirPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDocDirPO::getProjectId, projectId);
        wrapper.eq(PmDocDirPO::getDelFlag, NOT_DELETED);
        return PmDocDirConverter.toDomainList(mapper.selectList(wrapper));
    }
}
