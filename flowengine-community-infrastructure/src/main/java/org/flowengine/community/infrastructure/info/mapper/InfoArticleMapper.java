package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;

import java.util.List;
import java.util.Map;

/**
 * 信息文章 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoArticleMapper extends BaseMapper<InfoArticlePO> {

    /**
     * 文章分页查询（join 发布人姓名，排序：置顶时间 > 加精时间 > 创建时间倒序）
     * <p>
     * 参数统一为 Map（与社区模块既有 selectArticleList 风格一致，避免 XML 跨模块依赖 DTO）：
     * <ul>
     *   <li>keyword     标题模糊关键字（LIKE 参数化防注入）</li>
     *   <li>columnId    栏目ID</li>
     *   <li>classId     分类ID</li>
     *   <li>userId      发布人ID</li>
     *   <li>auditStatus 审核状态（null 表示不限，默认查已通过）</li>
     *   <li>topFlag     置顶标志</li>
     *   <li>eliteFlag   加精标志</li>
     *   <li>bannerFlag  轮播标志</li>
     *   <li>videoFlag   视频文章标志（1查视频 0查图文）</li>
     *   <li>special     专题ID</li>
     *   <li>visibleUsers 可见用户ID白名单（List，配合 del_flag 过滤）</li>
     *   <li>offset/limit 分页偏移与条数</li>
     * </ul>
     *
     * @return 文章行数据（Map 含 join 出的 createByName）
     */
    List<Map<String, Object>> selectArticlePage(@Param("params") Map<String, Object> params);

    /**
     * 文章分页总数（与 selectArticlePage 条件一致）
     */
    long selectArticlePageCount(@Param("params") Map<String, Object> params);

    /**
     * 一篇文章的阅读明细（join sys_user 取阅读人姓名）
     *
     * @param articleId 文章ID
     * @return [{userId, userName, readTime}]，按阅读时间倒序
     */
    List<Map<String, Object>> selectArticleReaders(@Param("articleId") Long articleId);

    /**
     * 按发布人ID查其姓名与所属部门。
     * <p>文章表不存部门，user_name 也只是发布那一刻的快照（早期数据为空），
     * 详情走的是 selectById（不带 join），所以单独提供这个查询供详情回填。
     * 查不到（发布人为空、用户已注销）时返回 null。</p>
     *
     * @param userId 发布人用户ID
     * @return {nickName, deptName}，无则 null
     */
    Map<String, Object> selectPublisherInfo(@Param("userId") String userId);

    /** 原子递增阅读数（防并发丢失更新） */
    int incrementReadCount(@Param("id") Long id);

    /** 原子递增点赞数 */
    int incrementLikeCount(@Param("id") Long id);

    /** 原子递减点赞数（下限0） */
    int decrementLikeCount(@Param("id") Long id);

    /** 原子递增评论数（delta 可正可负） */
    int incrementCommentCount(@Param("id") Long id, @Param("delta") int delta);

    /** 原子递增分享数 */
    int incrementShareCount(@Param("id") Long id);

    /**
     * 按栏目分组统计文章总数和当前用户未读数（角标用）
     *
     * @param ids           栏目ID列表
     * @param currentUserId 当前登录用户ID（为空则未读=总数）
     * @param videoFlag     视频标志（1仅视频 0仅图文 null不限）
     * @return [{columnId, counts, unRead}]
     */
    List<Map<String, Object>> selectColumnCounts(@Param("ids") List<String> ids,
                                                  @Param("currentUserId") String currentUserId,
                                                  @Param("videoFlag") String videoFlag);

    /**
     * 按分类分组统计文章总数和当前用户未读数（角标用）
     *
     * @param ids           分类ID列表
     * @param currentUserId 当前登录用户ID
     * @param videoFlag     视频标志
     * @return [{classId, counts, unRead}]
     */
    List<Map<String, Object>> selectClassCounts(@Param("ids") List<String> ids,
                                                 @Param("currentUserId") String currentUserId,
                                                 @Param("videoFlag") String videoFlag);

    /**
     * 统计：按文章表的 column_id 分组计数（柱状图/饼图用）
     * <p>不 JOIN 栏目表：发布栏目口径在信息系统配置的【新建文章栏目配置】，
     * 名称由 Service 按配置映射，遗留 info_column 表已不是数据源。</p>
     *
     * @return [{columnId, counts}]
     */
    List<Map<String, Object>> countGroupByColumnId();

    /**
     * 统计：按文章表的 class_id 分组计数（信息类型分布饼图用）
     * <p>与 countGroupByColumnId 同一口径，名称由 Service 按【新建文章栏目配置】的栏目树映射。</p>
     *
     * @return [{classId, counts}]
     */
    List<Map<String, Object>> countGroupByClassId();

    /**
     * 统计：按日期分组的发布数量（近7天趋势）
     */
    List<Map<String, Object>> countByDate();

    /**
     * 统计：按点赞数排序的热门文章 TopN
     */
    List<Map<String, Object>> topByLikeCount(@Param("limit") int limit);

    /**
     * 统计：按收藏人数排序的热门文章 TopN（收藏数现算自 info_article_collection，文章表没有该列）
     *
     * @return [{id, title, likeCount, readCount, collectCount}]
     */
    List<Map<String, Object>> topByCollectCount(@Param("limit") int limit);
}