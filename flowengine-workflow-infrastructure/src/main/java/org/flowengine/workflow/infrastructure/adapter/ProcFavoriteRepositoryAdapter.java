package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.ProcFavoriteRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcFavoriteMapper;
import org.springframework.stereotype.Component;

/**
 * 流程定义收藏清理仓储适配器（AD-002 第八批，ModelApplicationService 注入端口化）。
 *
 * <p>薄委托：自定义 SQL 原样转交 {@link ProcFavoriteMapper}（fe_wf_proc_favorite），
 * 不判空、不吞异常、不改返回值语义。与 WfFavoriteRepositoryAdapter（fe_wf_favorite）
 * 落不同表，刻意分立。
 */
@Component
@RequiredArgsConstructor
public class ProcFavoriteRepositoryAdapter implements ProcFavoriteRepository {

    private final ProcFavoriteMapper procFavoriteMapper;

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return procFavoriteMapper.deleteByProcKey(procKey);
    }
}