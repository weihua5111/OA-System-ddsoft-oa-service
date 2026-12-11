package org.flowengine.workflow.domain.repository;

/**
 * 流程定义收藏清理仓储端口（fe_wf_proc_favorite，DDD 端口）。
 *
 * <p>AD-002 第八批（ModelApplicationService 注入端口化）新增：只承载模型彻底删除
 * 级联清理用到的「按流程定义 key 删除收藏」这一个动作。
 *
 * <p><b>为什么独立建端口而不复用 {@link WfFavoriteRepository}</b>：两者落不同表
 * （fe_wf_proc_favorite vs fe_wf_favorite），按第五批「表不同源刻意分立」的先例分开。
 */
public interface ProcFavoriteRepository {

    /**
     * 按流程定义 key 删除收藏（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code procFavoriteMapper.deleteByProcKey} 直连。
     *
     * @param procKey 流程定义 key（=modelKey）
     * @return 受影响行数
     */
    int deleteByProcKey(String procKey);
}