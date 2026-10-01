package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioVersionMapper;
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
 * @author chenweihua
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
     * 20260916-chenweihua: 列表不返回 snapshot 大字段。
     * 一个版本快照可达数 MB，若随列表返回，打开版本面板会拉取几十 MB 数据。
     * 只有用户点击「恢复该版本」时才按 id 单独取 snapshot。
     */
    @Override
    public List<StudioVersion> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioVersion::getId, StudioVersion::getProjectId, StudioVersion::getPageId,
                StudioVersion::getVersionLabel, StudioVersion::getNodeCount,
                StudioVersion::getCreateBy, StudioVersion::getCreateTime);
        wrapper.eq(StudioVersion::getProjectId, projectId)
               .eq(StudioVersion::getDelFlag, NOT_DELETED)
               .orderByDesc(StudioVersion::getCreateTime);
        return studioVersionMapper.selectList(wrapper);
    }

    @Override
    public StudioVersion selectById(Long id) {
        LambdaQueryWrapper<StudioVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVersion::getId, id).eq(StudioVersion::getDelFlag, NOT_DELETED);
        return studioVersionMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioVersion entity) {
        return studioVersionMapper.insert(entity);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<StudioVersion> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVersion::getId, id)
               .eq(StudioVersion::getDelFlag, NOT_DELETED)
               .set(StudioVersion::getDelFlag, DELETED);
        return studioVersionMapper.update(null, wrapper);
    }

    @Override
    public long countByProject(Long projectId) {
        if (projectId == null) {
            return 0L;
        }
        LambdaQueryWrapper<StudioVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVersion::getProjectId, projectId)
               .eq(StudioVersion::getDelFlag, NOT_DELETED);
        return studioVersionMapper.selectCount(wrapper);
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVersion> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVersion::getProjectId, projectId)
               .eq(StudioVersion::getDelFlag, NOT_DELETED)
               .set(StudioVersion::getDelFlag, DELETED);
        int rows = studioVersionMapper.update(null, wrapper);
        log.debug("[StudioVersion] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }

    /**
     * 20260916-chenweihua: 删除项目下最旧的 N 个版本，用于版本数量上限控制。
     * 保留近 N 个快照即可满足回溯需求，无上限会让一个项目累积出上千个快照。
     */
    public int deleteOldestExceed(Long projectId, int keepCount) {
        if (projectId == null || keepCount < 0) {
            return 0;
        }
        LambdaQueryWrapper<StudioVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioVersion::getId)
               .eq(StudioVersion::getProjectId, projectId)
               .eq(StudioVersion::getDelFlag, NOT_DELETED)
               .orderByDesc(StudioVersion::getCreateTime)
               .last("OFFSET " + keepCount);
        List<StudioVersion> overflow = studioVersionMapper.selectList(wrapper);
        if (overflow.isEmpty()) {
            return 0;
        }
        List<Long> ids = overflow.stream().map(StudioVersion::getId).toList();
        LambdaUpdateWrapper<StudioVersion> update = new LambdaUpdateWrapper<>();
        update.in(StudioVersion::getId, ids)
              .eq(StudioVersion::getDelFlag, NOT_DELETED)
              .set(StudioVersion::getDelFlag, DELETED);
        int rows = studioVersionMapper.update(null, update);
        log.debug("[StudioVersion] 清理超出上限的 {} 个版本, projectId={}", rows, projectId);
        return rows;
    }
}
