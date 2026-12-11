package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstFavorite;
import java.util.List;
import java.util.Optional;

/**
 * 流程实例收藏仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义流程实例收藏的数据访问接口
 */
public interface InstFavoriteRepository {

    /**
     * 保存收藏
     */
    InstFavorite save(InstFavorite instFavorite);

    /**
     * 删除收藏
     */
    void delete(String userId, String instId);

    /**
     * 删除收藏并返回影响行数。
     *
     * <p>20261212-chenweihua：AD-002 第三批 WorkflowFavoriteApplicationService.cancelFavorite
     * 迁移前消费 {@code InstFavoriteMapper#deleteByUserAndInst} 的 int 返回值写日志
     * （「取消收藏结果: result={}」）。既有 {@link #delete} 返回 void 拿不到行数，
     * 为逐字保留该日志另增本方法；二者底层同一条 Mapper 删除，仅返回值口径不同。
     *
     * @param userId 用户ID
     * @param instId 流程实例ID
     * @return 影响行数（Mapper 原样返回）
     */
    int deleteByUserAndInst(String userId, String instId);

    /**
     * 检查是否已收藏
     */
    boolean existsByUserAndInst(String userId, String instId);

    /**
     * 获取用户收藏数量
     */
    int countByUser(String userId);

    /**
     * 获取实例收藏数量
     */
    int countByInst(String instId);

    /**
     * 分页查询用户收藏的流程实例ID列表
     */
    List<String> selectInstIdsByUser(String userId, int limit, int offset);
}
