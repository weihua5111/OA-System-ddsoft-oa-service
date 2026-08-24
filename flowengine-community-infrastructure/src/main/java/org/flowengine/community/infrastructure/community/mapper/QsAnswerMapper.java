package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.QsAnswerPO;

import java.util.List;
import java.util.Map;

/**
 * 问答回答Mapper
 */
@Mapper
public interface QsAnswerMapper extends BaseMapper<QsAnswerPO> {

    List<Map<String, Object>> selectAnswerListByQuestion(
            @Param("questionId") String questionId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectAnswerListCountByQuestion(@Param("questionId") String questionId);

    List<Map<String, Object>> selectReplyListByParent(
            @Param("parentId") String parentId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectReplyListCountByParent(@Param("parentId") String parentId);

    int selectAnswerCountByQuestion(@Param("questionId") String questionId);

    void markAccept(@Param("id") Long id);

    void unmarkAccept(@Param("id") Long id);

    void incrementLikeCount(@Param("id") Long id);

    void decrementLikeCount(@Param("id") Long id);
}