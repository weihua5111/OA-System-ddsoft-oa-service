package org.flowengine.community.facade;

import org.flowengine.community.facade.dto.ArticleDTO;
import org.flowengine.community.facade.dto.ArticleDetailDTO;
import org.flowengine.community.facade.dto.ArticleQueryDTO;
import org.flowengine.common.result.PageResult;

import java.util.Map;

/**
 * 社区文章防腐层接口
 * <p>
 * 隔离外部依赖，提供稳定的内部接口
 * 封装文章查询、发布、删除等操作
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
public interface CommunityArticleFacade {

    /**
     * 分页查询文章列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<ArticleDTO> listArticles(ArticleQueryDTO query);

    /**
     * 获取文章详情
     *
     * @param id 文章ID
     * @return 文章详情
     */
    ArticleDetailDTO getArticleDetail(Long id);

    /**
     * 发布文章
     *
     * @param title 文章标题
     * @param content 文章内容
     * @param columnId 栏目ID
     * @param classId 分类ID
     * @param tag 标签
     * @return 新增的文章ID
     */
    Long publishArticle(String title, String content, String columnId, String classId, String tag);

    /**
     * 删除文章
     *
     * @param id 文章ID
     * @return 是否成功
     */
    boolean deleteArticle(Long id);

    /**
     * 批量删除文章
     *
     * @param ids 文章ID列表
     * @return 删除数量
     */
    int batchDeleteArticles(java.util.List<Long> ids);

    /**
     * 审核文章
     *
     * @param ids 文章ID列表
     * @param auditStatus 审核状态
     * @return 审核数量
     */
    int batchAuditArticles(java.util.List<Long> ids, String auditStatus);

    /**
     * 文章点赞
     *
     * @param id 文章ID
     * @return 是否成功
     */
    boolean likeArticle(Long id);

    /**
     * 获取热门文章
     *
     * @param limit 数量限制
     * @return 热门文章列表
     */
    java.util.List<Map<String, Object>> getHotArticles(int limit);
}
