package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.subscription.WfFavorite;

import java.util.List;

/**
 * 流程收藏仓储接口（domain 端口）。
 *
 * <p> 第 6 批新增：把 FavoriteProcessApplicationService 对
 * infrastructure WfFavoritePO/WfFavoriteMapper 的依赖收敛为领域语义，
 * 出参复用领域模型 {@link WfFavorite}。只放当前真正被调用的方法。
 *
 */
public interface WfFavoriteRepository {

    /** 查询用户收藏的特定目标。 */
    WfFavorite findByUserAndTarget(String userId, String favoriteType, String procKey,
                                   String instId, String status);

    /** 新增收藏。 */
    void save(WfFavorite favorite);

    /** 按主键更新收藏。 */
    void update(WfFavorite favorite);

    /** 查询用户某状态下的全部收藏。 */
    List<WfFavorite> findByUserIdAndStatus(String userId, String status);

    /**
     * 分页查询用户收藏（按 keyword 模糊匹配 procKey/procName），按收藏时间倒序。
     */
    List<WfFavorite> findPageByUser(String userId, String favoriteType, String status,
                                    String keyword, int pageNo, int pageSize);

    /** 统计用户收藏数量（与 findPageByUser 过滤条件一致）。 */
    long countByUser(String userId, String favoriteType, String status, String keyword);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按流程 key 删除收藏（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code wfFavoriteMapper.deleteByProcKey} 直连。
     */
    int deleteByProcKey(String procKey);
}
