package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.SearchFavorite;

import java.util.List;

/**
 * 搜索收藏仓储接口（DDD 端口）
 * <p>
 * 封装 fe_search_favorite 表的读写操作，应用层通过此接口访问搜索收藏，不直接依赖 Mapper/PO。
 * <p>
 * 20261013-A0-2 lane：方法按 GlobalSearchApplicationService 的实际用法逐个长出，不增不减
 * （insert / selectByUserId / countByUserIdAndKeyword / deleteByIdAndUserId / deleteAllByUserId）。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface SearchFavoriteRepository {

    /**
     * 新增一条收藏
     * <p>
     * id 由 MP ASSIGN_ID 生成并回填，故返回保存后的领域模型（含 id），
     * 与 Mapper#insert 的"回填到入参"语义等价且更显式——调用方需要拿这个 id 作为接口返回值。
     *
     * @param favorite 待新增的收藏（id 应为 null）
     * @return 保存后的收藏（含回填的主键 id）
     */
    SearchFavorite insert(SearchFavorite favorite);

    /**
     * 查询用户所有收藏（按排序值升序）
     *
     * @param userId 用户ID
     * @return 收藏列表
     */
    List<SearchFavorite> findByUserId(String userId);

    /**
     * 检查关键词是否已收藏
     *
     * @param userId  用户ID
     * @param keyword 关键词
     * @return 命中条数
     */
    int countByUserIdAndKeyword(String userId, String keyword);

    /**
     * 删除用户指定ID的收藏
     *
     * @param id     主键
     * @param userId 用户ID
     * @return 影响行数
     */
    int deleteByIdAndUserId(Long id, String userId);

    /**
     * 清空用户所有收藏
     *
     * @param userId 用户ID
     * @return 影响行数
     */
    int deleteAllByUserId(String userId);
}
