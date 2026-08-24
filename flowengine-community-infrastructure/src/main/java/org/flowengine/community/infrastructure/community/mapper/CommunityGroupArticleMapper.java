package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityGroupArticlePO;

/**
 * 社区小组文章 Mapper 接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CommunityGroupArticleMapper extends BaseMapper<CommunityGroupArticlePO> {

    /**
     * 分页查询小组文章列表
     *
     * @param page       分页对象
     * @param groupId    小组ID
     * @param auditStatus 审核状态
     * @param keyword    关键词
     * @return 文章分页列表
     */
    IPage<CommunityGroupArticlePO> selectArticlePage(Page<CommunityGroupArticlePO> page,
                                                      @Param("groupId") Long groupId,
                                                      @Param("auditStatus") String auditStatus,
                                                      @Param("keyword") String keyword);

    /**
     * 分页查询待审核文章列表
     *
     * @param page    分页对象
     * @param groupId 小组ID
     * @return 待审核文章列表
     */
    IPage<CommunityGroupArticlePO> selectPendingArticlePage(Page<CommunityGroupArticlePO> page,
                                                             @Param("groupId") Long groupId);

    /**
     * 根据小组和文章查询关联记录
     *
     * @param groupId   小组ID
     * @param articleId 文章ID
     * @return 关联记录
     */
    CommunityGroupArticlePO selectByGroupAndArticle(@Param("groupId") Long groupId,
                                                    @Param("articleId") Long articleId);

    /**
     * 查询小组文章数量
     *
     * @param groupId 小组ID
     * @param status  审核状态
     * @return 文章数量
     */
    Integer selectArticleCount(@Param("groupId") Long groupId,
                               @Param("status") String status);
}
