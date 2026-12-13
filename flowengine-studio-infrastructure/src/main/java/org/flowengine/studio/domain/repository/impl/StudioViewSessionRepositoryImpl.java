package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioViewSessionMapper;
import org.flowengine.infrastructure.studio.persistence.StudioViewSessionPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioViewSessionConverter;
import org.flowengine.studio.domain.model.entity.StudioViewSession;
import org.flowengine.studio.domain.repository.StudioViewSessionRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * Studio 视口会话仓储实现（DDD Infrastructure 层）
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioViewSessionRepositoryImpl implements StudioViewSessionRepository {

    private final StudioViewSessionMapper studioViewSessionMapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public StudioViewSession selectByUserProjectPage(Long userId, Long projectId, Long pageId) {
        LambdaQueryWrapper<StudioViewSessionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioViewSessionPO::getUserId, userId)
               .eq(StudioViewSessionPO::getProjectId, projectId)
               .eq(StudioViewSessionPO::getPageId, pageId)
               .eq(StudioViewSessionPO::getDelFlag, NOT_DELETED)
               .last("LIMIT 1");
        return StudioViewSessionConverter.toDomain(studioViewSessionMapper.selectOne(wrapper));
    }

    @Override
    public int upsert(StudioViewSession entity) {
        if (entity.getUserId() == null || entity.getProjectId() == null || entity.getPageId() == null) {
            // 三维定位任一缺失即无法落库，显式告警而非静默吞掉，
            // 便于定位「视口没保存」的调用方问题（正常路径由 Service 层校验拦截，此为双保险）
            log.warn("[StudioViewSession] upsert 跳过：user/project/page 不完整 user={}, project={}, page={}",
                    entity.getUserId(), entity.getProjectId(), entity.getPageId());
            return 0;
        }
        // 自定义 @Insert 不经 MP 的 ASSIGN_ID 生成，主键由应用侧雪花补齐
        if (entity.getId() == null) {
            entity.setId(IdWorker.getId());
        }
        entity.setDelFlag(NOT_DELETED);
        entity.setUpdateTime(LocalDateTime.now());
        // ON CONFLICT 原子 upsert，消除「先 update 失败再 insert」的并发竞态
        return studioViewSessionMapper.upsert(StudioViewSessionConverter.toPO(entity));
    }

    /**
     * 删项目级联清视口。与其余子表一致走 del_flag 逻辑删除，
     * 不做物理删 —— 误删项目时还能靠回滚脚本把视口捞回来。
     */
    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioViewSessionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioViewSessionPO::getProjectId, projectId)
               .eq(StudioViewSessionPO::getDelFlag, NOT_DELETED)
               .set(StudioViewSessionPO::getDelFlag, DELETED);
        int rows = studioViewSessionMapper.update(null, wrapper);
        log.debug("[StudioViewSession] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}