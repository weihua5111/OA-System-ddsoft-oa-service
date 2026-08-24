package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.ArticleInfoPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 文章信息Mapper
 */
@Mapper
public interface ArticleInfoMapper extends BaseMapper<ArticleInfoPO> {

    List<Map<String, Object>> selectArticleList(
            @Param("keyword") String keyword,
            @Param("columnId") String columnId,
            @Param("classId") String classId,
            @Param("userId") String userId,
            @Param("auditStatus") String auditStatus,
            @Param("topFlag") String topFlag,
            @Param("eliteFlag") String eliteFlag,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectArticleListCount(
            @Param("keyword") String keyword,
            @Param("columnId") String columnId,
            @Param("classId") String classId,
            @Param("userId") String userId,
            @Param("auditStatus") String auditStatus,
            @Param("topFlag") String topFlag,
            @Param("eliteFlag") String eliteFlag);

    List<Map<String, Object>> selectByUserId(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectCountByUserId(@Param("userId") String userId);

    /** 原子递增阅读数 */
    int incrementReadCount(@Param("id") Long id);

    /** 原子递增点赞数 */
    int incrementLikeCount(@Param("id") Long id);

    /** 原子递减点赞数 */
    int decrementLikeCount(@Param("id") Long id);

    /** 原子递增评论数 */
    int incrementCommentCount(@Param("id") Long id, @Param("delta") int delta);

    /** 原子递增分享数 */
    int incrementShareCount(@Param("id") Long id);

    /** 批量删除（软删除） */
    int batchDeleteArticles(
            @Param("ids") List<Long> ids,
            @Param("userId") String userId,
            @Param("updateTime") LocalDateTime updateTime);

    /** 批量更新审核状态 */
    int batchUpdateAuditStatus(
            @Param("ids") List<Long> ids,
            @Param("auditStatus") String auditStatus,
            @Param("auditUserId") String auditUserId,
            @Param("auditDate") LocalDateTime auditDate);
}
