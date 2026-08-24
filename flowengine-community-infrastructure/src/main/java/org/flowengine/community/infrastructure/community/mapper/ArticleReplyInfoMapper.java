package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.ArticleReplyInfoPO;

import java.util.List;
import java.util.Map;

/**
 * 文章评论Mapper
 */
@Mapper
public interface ArticleReplyInfoMapper extends BaseMapper<ArticleReplyInfoPO> {

    List<Map<String, Object>> selectCommentListByArticle(
            @Param("articleId") String articleId,
            @Param("auditStatus") String auditStatus,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectCommentListCountByArticle(
            @Param("articleId") String articleId,
            @Param("auditStatus") String auditStatus);

    List<Map<String, Object>> selectReplyListByReplyId(
            @Param("replyId") String replyId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectReplyListCountByReplyId(@Param("replyId") String replyId);

    /** 批量更新审核状态 */
    int batchUpdateAuditStatus(
            @Param("ids") List<Long> ids,
            @Param("auditStatus") String auditStatus,
            @Param("auditUserId") String auditUserId);
}
