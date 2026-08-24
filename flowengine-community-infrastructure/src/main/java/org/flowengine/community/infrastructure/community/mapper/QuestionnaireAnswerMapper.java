package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireAnswerPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 问卷答案Mapper
 */
@Mapper
public interface QuestionnaireAnswerMapper extends BaseMapper<QuestionnaireAnswerPO> {

    /**
     * 批量插入答案
     */
    int batchInsertAnswers(@Param("list") List<QuestionnaireAnswerPO> answers);

    /**
     * 查询用户的问卷答案
     */
    List<Map<String, Object>> selectAnswersByUserAndQuestionnaire(
            @Param("questionnaireId") Long questionnaireId,
            @Param("userId") String userId);

    /**
     * 查询某题目的答案统计
     */
    List<Map<String, Object>> selectAnswerStatisticsByQuestion(@Param("questionId") Long questionId);

    /**
     * 统计问卷参与人数
     */
    int countDistinctParticipants(@Param("questionnaireId") Long questionnaireId);

    /**
     * 检查用户是否已提交
     */
    int checkUserSubmitted(
            @Param("questionnaireId") Long questionnaireId,
            @Param("userId") String userId);

    /**
     * 删除用户答案（软删除）
     */
    int deleteUserAnswers(
            @Param("questionnaireId") Long questionnaireId,
            @Param("userId") String userId,
            @Param("updateTime") LocalDateTime updateTime);

    /**
     * 删除问卷所有答案
     */
    int deleteByQuestionnaireId(@Param("questionnaireId") Long questionnaireId);

    /**
     * 查询用户已参与的问卷ID列表
     */
    List<Map<String, Object>> selectParticipatedQuestionnaireIds(@Param("userId") String userId);

    /**
     * 查询某题目的所有选项
     */
    List<Map<String, Object>> selectOptionsByQuestionId(@Param("questionId") Long questionId);

    /**
     * 查询问卷参与者列表（分页）
     */
    List<Map<String, Object>> selectParticipants(
            @Param("questionnaireId") Long questionnaireId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计用户已参与的问卷数量
     */
    int countDistinctParticipantsByUser(@Param("userId") String userId);
}
