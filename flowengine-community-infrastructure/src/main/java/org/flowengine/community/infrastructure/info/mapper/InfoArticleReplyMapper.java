package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleReplyPO;

import java.util.List;
import java.util.Map;

/**
 * 信息回复 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoArticleReplyMapper extends BaseMapper<InfoArticleReplyPO> {

    /**
     * 回复分页查询（LEFT JOIN 回复内容表取富文本正文）
     * <p>
     * 参数（Map）：articleId 文章ID、replyId 父回复ID（null=查一级回复）、
     * auditStatus 审核状态、keyword 内容关键字、offset/limit 分页。
     *
     * @return 回复行数据
     */
    List<Map<String, Object>> selectReplyPage(@Param("params") Map<String, Object> params);

    /** 回复分页总数 */
    long selectReplyPageCount(@Param("params") Map<String, Object> params);

    /**
     * 查询单个回复的正文及点赞信息
     *
     * @param id            回复ID
     * @param currentUserId 当前登录用户ID（用于判断是否已点赞，为空则查不到）
     * @return 回复行数据（含 handlerReplyContent, likeNum, isZan）
     */
    Map<String, Object> selectReplyContent(@Param("id") Long id, @Param("currentUserId") String currentUserId);
}