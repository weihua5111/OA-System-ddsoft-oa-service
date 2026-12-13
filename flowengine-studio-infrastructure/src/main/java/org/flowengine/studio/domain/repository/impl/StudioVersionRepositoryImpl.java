package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioVersionMapper;
import org.flowengine.infrastructure.studio.persistence.StudioVersionPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioVersionConverter;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.repository.StudioVersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 版本快照仓储实现（DDD Infrastructure 层）
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioVersionRepositoryImpl implements StudioVersionRepository {

    private final StudioVersionMapper studioVersionMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    /**
     * 列表不返回 snapshot 大字段。
     * 一个版本快照可达数 MB，若随列表返回，打开版本面板会拉取几十 MB 数据。
     * 只有用户点击「恢复该版本」时才按 id 单独取 snapshot。
     */
    @Override
    public List<StudioVersion> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioVersionPO::getId, StudioVersionPO::getProjectId, StudioVersionPO::getPageId,
                StudioVersionPO::getVersionLabel, StudioVersionPO::getNodeCount,
                StudioVersionPO::getCreateBy, StudioVersionPO::getCreateTime);
        wrapper.eq(StudioVersionPO::getProjectId, projectId)
               .eq(StudioVersionPO::getDelFlag, NOT_DELETED)
               .orderByDesc(StudioVersionPO::getCreateTime);
        return StudioVersionConverter.toDomainList(studioVersionMapper.selectList(wrapper));
    }

    @Override
    public StudioVersion selectById(Long id) {
        LambdaQueryWrapper<StudioVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVersionPO::getId, id).eq(StudioVersionPO::getDelFlag, NOT_DELETED);
        return StudioVersionConverter.toDomain(studioVersionMapper.selectOne(wrapper));
    }

    @Override
    public int insert(StudioVersion entity) {
        StudioVersionPO po = StudioVersionConverter.toPO(entity);
        int rows = studioVersionMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<StudioVersionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVersionPO::getId, id)
               .eq(StudioVersionPO::getDelFlag, NOT_DELETED)
               .set(StudioVersionPO::getDelFlag, DELETED);
        return studioVersionMapper.update(null, wrapper);
    }

    @Override
    public long countByProject(Long projectId) {
        if (projectId == null) {
            return 0L;
        }
        LambdaQueryWrapper<StudioVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVersionPO::getProjectId, projectId)
               .eq(StudioVersionPO::getDelFlag, NOT_DELETED);
        return studioVersionMapper.selectCount(wrapper);
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVersionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVersionPO::getProjectId, projectId)
               .eq(StudioVersionPO::getDelFlag, NOT_DELETED)
               .set(StudioVersionPO::getDelFlag, DELETED);
        int rows = studioVersionMapper.update(null, wrapper);
        log.debug("[StudioVersion] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }

    /**
     * 删除项目下最旧的 N 个版本，用于版本数量上限控制。
     * 保留近 N 个快照即可满足回溯需求，无上限会让一个项目累积出上千个快照。
     */
    public int deleteOldestExceed(Long projectId, int keepCount) {
        if (projectId == null || keepCount < 0) {
            return 0;
        }
        LambdaQueryWrapper<StudioVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioVersionPO::getId)
               .eq(StudioVersionPO::getProjectId, projectId)
               .eq(StudioVersionPO::getDelFlag, NOT_DELETED)
               .orderByDesc(StudioVersionPO::getCreateTime)
               .last("OFFSET " + keepCount);
        List<StudioVersion> overflow = StudioVersionConverter.toDomainList(studioVersionMapper.selectList(wrapper));
        if (overflow.isEmpty()) {
            return 0;
        }
        List<Long> ids = overflow.stream().map(StudioVersion::getId).toList();
        LambdaUpdateWrapper<StudioVersionPO> update = new LambdaUpdateWrapper<>();
        update.in(StudioVersionPO::getId, ids)
              .eq(StudioVersionPO::getDelFlag, NOT_DELETED)
              .set(StudioVersionPO::getDelFlag, DELETED);
        int rows = studioVersionMapper.update(null, update);
        log.debug("[StudioVersion] 清理超出上限的 {} 个版本, projectId={}", rows, projectId);
        return rows;
    }
}
