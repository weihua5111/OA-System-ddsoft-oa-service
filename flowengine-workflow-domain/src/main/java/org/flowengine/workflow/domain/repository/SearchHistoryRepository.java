package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.portal.SearchHistory;

import java.util.List;

/**
 * 搜索历史仓储接口（DDD 端口）
 * <p>
 * 封装 fe_search_history 表的读写操作，应用层通过此接口访问搜索历史，不直接依赖 Mapper/PO。
 * <p>
 * 20261013-A0-2 lane：方法按 GlobalSearchApplicationService 的实际用法逐个长出，不增不减
 * （insert / selectDistinctByUserId / countByUserIdAndKeyword / deleteByUserIdAndKeyword /
 * deleteAllByUserId / deleteOldRecords）。
 * <p>
 * 去重口径（DISTINCT ON (keyword) 后再按 create_time DESC 排序）与 LIMIT 全部留在 Mapper 里，
 * 端口只描述"要什么"，不重复表达 SQL。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface SearchHistoryRepository {

    /**
     * 新增一条搜索历史
     *
     * @param history 待新增的历史记录
     * @return 影响行数（与 Mapper#insert 语义一致，未擅自收敛为 void）
     */
    int insert(SearchHistory history);

    /**
     * 查询用户搜索历史（按关键词去重，最终按最近搜索时间倒序，取最近 limit 条）
     *
     * @param userId 用户ID
     * @param limit  返回条数上限
     * @return 历史列表
     */
    List<SearchHistory> findDistinctByUserId(String userId, int limit);

    /**
     * 检查关键词是否已存在
     *
     * @param userId  用户ID
     * @param keyword 关键词
     * @return 命中条数
     */
    int countByUserIdAndKeyword(String userId, String keyword);

    /**
     * 删除用户指定关键词的历史记录
     *
     * @param userId  用户ID
     * @param keyword 关键词
     * @return 影响行数
     */
    int deleteByUserIdAndKeyword(String userId, String keyword);

    /**
     * 清空用户所有搜索历史
     *
     * @param userId 用户ID
     * @return 影响行数
     */
    int deleteAllByUserId(String userId);

    /**
     * 清理过期历史记录（保留最近 keepCount 条）
     *
     * @param userId    用户ID
     * @param keepCount 保留条数
     * @return 影响行数
     */
    int deleteOldRecords(String userId, int keepCount);
}
