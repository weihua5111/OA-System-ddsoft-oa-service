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
