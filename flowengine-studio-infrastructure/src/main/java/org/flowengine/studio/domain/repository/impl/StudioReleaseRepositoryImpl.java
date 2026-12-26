package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.studio.mapper.StudioReleaseMapper;
import org.flowengine.infrastructure.studio.persistence.StudioReleasePO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioReleaseConverter;
import org.flowengine.studio.domain.model.entity.StudioRelease;
import org.flowengine.studio.domain.repository.StudioReleaseRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** Studio 发布/导出记录仓储实现（租户隔离由全局租户插件统一处理）。 */
@RequiredArgsConstructor
@Repository
public class StudioReleaseRepositoryImpl implements StudioReleaseRepository {

    private final StudioReleaseMapper studioReleaseMapper;

    @Override
    public StudioRelease selectById(Long id) {
        return StudioReleaseConverter.toDomain(studioReleaseMapper.selectById(id));
    }

    @Override
    public List<StudioRelease> selectListByProject(Long projectId, String kind, int limit) {
        LambdaQueryWrapper<StudioReleasePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioReleasePO::getId, StudioReleasePO::getProjectId, StudioReleasePO::getKind,
                StudioReleasePO::getReleaseLabel, StudioReleasePO::getPageCount, StudioReleasePO::getStatus,
                StudioReleasePO::getContentDigest, StudioReleasePO::getVersion, StudioReleasePO::getCreatedBy,
                StudioReleasePO::getCreateTime, StudioReleasePO::getUpdateTime);
        wrapper.eq(StudioReleasePO::getProjectId, projectId)
                .eq(kind != null && !kind.isBlank(), StudioReleasePO::getKind, kind)
                .orderByDesc(StudioReleasePO::getCreateTime)
                .orderByDesc(StudioReleasePO::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit, 50)));
        return StudioReleaseConverter.toDomainList(studioReleaseMapper.selectList(wrapper));
    }

    @Override
    public int insert(StudioRelease release) {
        StudioReleasePO po = StudioReleaseConverter.toPO(release);
        int rows = studioReleaseMapper.insert(po);
        release.setId(po.getId());
        return rows;
    }

    @Override
    public int supersedeActive(Long projectId, String kind) {
        LambdaUpdateWrapper<StudioReleasePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioReleasePO::getProjectId, projectId)
                .eq(StudioReleasePO::getKind, kind)
                .eq(StudioReleasePO::getStatus, "ACTIVE")
                .set(StudioReleasePO::getStatus, "SUPERSEDED")
                .set(StudioReleasePO::getUpdateTime, LocalDateTime.now());
        return studioReleaseMapper.update(null, wrapper);
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioReleasePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioReleasePO::getProjectId, projectId)
                .set(StudioReleasePO::getStatus, "DELETED")
                .set(StudioReleasePO::getUpdateTime, LocalDateTime.now());
        return studioReleaseMapper.update(null, wrapper);
    }
}