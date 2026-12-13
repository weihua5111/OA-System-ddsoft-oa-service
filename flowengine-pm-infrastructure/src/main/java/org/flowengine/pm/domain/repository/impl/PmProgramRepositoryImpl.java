package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmProgramMapper;
import org.flowengine.infrastructure.pm.persistence.PmProgramPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmProgramConverter;
import org.flowengine.pm.domain.model.entity.PmProgram;
import org.flowengine.pm.domain.repository.PmProgramRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_program 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmProgramRepositoryImpl implements PmProgramRepository {

    private final PmProgramMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmProgram selectById(Long id) {
        LambdaQueryWrapper<PmProgramPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProgramPO::getId, id);
        wrapper.eq(PmProgramPO::getDelFlag, NOT_DELETED);
        return PmProgramConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmProgram> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmProgramPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmProgramPO::getId, ids);
        wrapper.eq(PmProgramPO::getDelFlag, NOT_DELETED);
        return PmProgramConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmProgram> selectPage(int pageNum, int pageSize, String name, String status) {
        LambdaQueryWrapper<PmProgramPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotBlank(name), PmProgramPO::getName, name);
        wrapper.eq(StringUtils.isNotBlank(status), PmProgramPO::getStatus, status);
        wrapper.orderByAsc(PmProgramPO::getSortNo).orderByDesc(PmProgramPO::getCreateTime);
        wrapper.eq(PmProgramPO::getDelFlag, NOT_DELETED);
        Page<PmProgramPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmProgramConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmProgram> selectAllOrderBySortNo() {
        LambdaQueryWrapper<PmProgramPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(PmProgramPO::getSortNo);
        wrapper.eq(PmProgramPO::getDelFlag, NOT_DELETED);
        return PmProgramConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmProgram> selectAll() {
        LambdaQueryWrapper<PmProgramPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProgramPO::getDelFlag, NOT_DELETED);
        return PmProgramConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByProgramCode(String programCode) {
        LambdaQueryWrapper<PmProgramPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProgramPO::getProgramCode, programCode);
        wrapper.eq(PmProgramPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmProgram entity) {
        PmProgramPO po = PmProgramConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmProgram patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmProgramPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmProgramPO::getId, patch.getId());
        wrapper.eq(PmProgramPO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmProgramPO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProgramCode() != null, PmProgramPO::getProgramCode, patch.getProgramCode())
               .set(patch.getName() != null, PmProgramPO::getName, patch.getName())
               .set(patch.getParentId() != null, PmProgramPO::getParentId, patch.getParentId())
               .set(patch.getOwnerId() != null, PmProgramPO::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmProgramPO::getOwnerName, patch.getOwnerName())
               .set(patch.getDescription() != null, PmProgramPO::getDescription, patch.getDescription())
               .set(patch.getStatus() != null, PmProgramPO::getStatus, patch.getStatus())
               .set(patch.getSortNo() != null, PmProgramPO::getSortNo, patch.getSortNo())
               .set(PmProgramPO::getUpdateBy, patch.getUpdateBy())
               .set(PmProgramPO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmProgramPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmProgramPO::getId, ids)
               .eq(PmProgramPO::getDelFlag, NOT_DELETED)
               .set(PmProgramPO::getDelFlag, DELETED)
               .set(PmProgramPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
