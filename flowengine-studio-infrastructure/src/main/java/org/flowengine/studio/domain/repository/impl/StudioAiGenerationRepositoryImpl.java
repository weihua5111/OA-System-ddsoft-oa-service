package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.studio.mapper.StudioAiGenerationMapper;
import org.flowengine.infrastructure.studio.persistence.StudioAiGenerationPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioAiGenerationConverter;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio AI 生成 run 记录仓储实现（租户隔离由全局租户插件统一处理）。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
@RequiredArgsConstructor
@Repository
public class StudioAiGenerationRepositoryImpl implements StudioAiGenerationRepository {

    private final StudioAiGenerationMapper studioAiGenerationMapper;

    @Override
    public int insert(StudioAiGeneration generation) {
        StudioAiGenerationPO po = StudioAiGenerationConverter.toPO(generation);
        int rows = studioAiGenerationMapper.insert(po);
        generation.setId(po.getId());
        return rows;
    }

    @Override
    public int updateRun(StudioAiGeneration generation) {
        if (generation == null || generation.getId() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioAiGenerationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioAiGenerationPO::getId, generation.getId())
                .set(StudioAiGenerationPO::getStatus, generation.getStatus())
                .set(StudioAiGenerationPO::getProjectId, generation.getProjectId())
                .set(StudioAiGenerationPO::getPageId, generation.getPageId())
                .set(StudioAiGenerationPO::getDraftId, generation.getDraftId())
                .set(StudioAiGenerationPO::getSessionId, generation.getSessionId())
                .set(StudioAiGenerationPO::getWorkaiRunId, generation.getWorkaiRunId())
                .set(StudioAiGenerationPO::getModelKey, generation.getModelKey())
                .set(StudioAiGenerationPO::getPromptTokens, generation.getPromptTokens())
                .set(StudioAiGenerationPO::getCompletionTokens, generation.getCompletionTokens())
                .set(StudioAiGenerationPO::getLatencyMs, generation.getLatencyMs())
                .set(StudioAiGenerationPO::getRepairCount, generation.getRepairCount())
                .set(StudioAiGenerationPO::getErrorCode, generation.getErrorCode())
                .set(StudioAiGenerationPO::getUpdateTime,
                        generation.getUpdateTime() == null ? LocalDateTime.now() : generation.getUpdateTime());
        // 20261228-chenweihua：wrapper.set 不经过 PO 上的 JsonbTypeHandler，jsonb 列必须显式 CAST，
        // 否则 PG 报「column "result_summary" is of type jsonb but expression is of type character varying」。
        setJsonb(wrapper, "fidelity", generation.getFidelityJson());
        setJsonb(wrapper, "result_summary", generation.getResultSummaryJson());
        return studioAiGenerationMapper.update(null, wrapper);
    }

    /** jsonb 列显式 CAST 写入（参数化绑定，空值置 NULL）。 */
    private static void setJsonb(LambdaUpdateWrapper<StudioAiGenerationPO> wrapper, String column, String json) {
        if (json == null) {
            wrapper.setSql(column + " = NULL");
        } else {
            wrapper.setSql(column + " = CAST({0} AS jsonb)", json);
        }
    }

    @Override
    public StudioAiGeneration selectById(Long id) {
        if (id == null) {
            return null;
        }
        return StudioAiGenerationConverter.toDomain(studioAiGenerationMapper.selectById(id));
    }

    @Override
    public StudioAiGeneration selectByRunId(String runId) {
        if (runId == null || runId.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<StudioAiGenerationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioAiGenerationPO::getRunId, runId).last("LIMIT 1");
        List<StudioAiGenerationPO> rows = studioAiGenerationMapper.selectList(wrapper);
        return rows == null || rows.isEmpty() ? null : StudioAiGenerationConverter.toDomain(rows.get(0));
    }

    @Override
    public List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
        LambdaQueryWrapper<StudioAiGenerationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(projectId != null, StudioAiGenerationPO::getProjectId, projectId)
                .eq(pageId != null, StudioAiGenerationPO::getPageId, pageId)
                .eq(status != null && !status.isBlank(), StudioAiGenerationPO::getStatus, status)
                .orderByDesc(StudioAiGenerationPO::getCreateTime)
                .orderByDesc(StudioAiGenerationPO::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit, 50)));
        return StudioAiGenerationConverter.toDomainList(studioAiGenerationMapper.selectList(wrapper));
    }
}
