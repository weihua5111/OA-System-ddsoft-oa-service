package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.QsQuestionPO;

import java.util.List;
import java.util.Map;

/**
 * 问答问题Mapper
 */
@Mapper
public interface QsQuestionMapper extends BaseMapper<QsQuestionPO> {

    List<Map<String, Object>> selectQuestionList(
            @Param("keyword") String keyword,
            @Param("columnId") String columnId,
            @Param("classId") String classId,
            @Param("tag") String tag,
            @Param("topFlag") String topFlag,
            @Param("eliteFlag") String eliteFlag,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectQuestionListCount(
            @Param("keyword") String keyword,
            @Param("columnId") String columnId,
            @Param("classId") String classId,
            @Param("tag") String tag,
            @Param("topFlag") String topFlag,
            @Param("eliteFlag") String eliteFlag);

    List<Map<String, Object>> selectByUserId(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectCountByUserId(@Param("userId") String userId);

    int selectQuestionCount(
            @Param("keyword") String keyword,
            @Param("columnId") String columnId,
            @Param("classId") String classId,
            @Param("tag") String tag,
            @Param("topFlag") String topFlag,
            @Param("eliteFlag") String eliteFlag);

    void incrementAnswerCount(@Param("id") Long id);

    void decrementAnswerCount(@Param("id") Long id);

    void incrementLikeCount(@Param("id") Long id);

    void decrementLikeCount(@Param("id") Long id);

    void incrementViewCount(@Param("id") Long id);

    void acceptAnswer(@Param("questionId") Long questionId, @Param("answerId") Long answerId);
}