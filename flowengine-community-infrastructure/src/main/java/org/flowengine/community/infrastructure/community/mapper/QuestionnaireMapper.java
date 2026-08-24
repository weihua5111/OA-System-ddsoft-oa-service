package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.QuestionnairePO;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireQuestionPO;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireOptionPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 问卷信息Mapper
 */
@Mapper
public interface QuestionnaireMapper extends BaseMapper<QuestionnairePO> {

    /**
     * 分页查询问卷列表
     */
    List<Map<String, Object>> selectQuestionnaireList(
            @Param("keyword") String keyword,
            @Param("state") Integer state,
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计问卷数量（统计总数）
     */
    int selectQuestionnaireCount(@Param("state") Integer state);

    /**
     * 统计问卷数量
     */
    int selectQuestionnaireCount(
            @Param("keyword") String keyword,
            @Param("state") Integer state,
            @Param("userId") String userId);

    /**
     * 获取问卷详情（含题目）
     */
    Map<String, Object> selectQuestionnaireDetail(@Param("id") Long id);

    /**
     * 获取问卷题目列表
     */
    List<Map<String, Object>> selectQuestionnaireQuestions(@Param("questionnaireId") Long questionnaireId);

    /**
     * 获取问卷题目选项
     */
    List<Map<String, Object>> selectQuestionOptions(@Param("questionnaireId") Long questionnaireId);

    /**
     * 更新问卷状态
     */
    int updateQuestionnaireState(
            @Param("id") Long id,
            @Param("state") String state,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    /**
     * 原子递增参与人数
     */
    int incrementSubmittedCount(@Param("id") Long id);

    /**
     * 删除问卷（软删除）
     */
    int deleteQuestionnaire(
            @Param("id") Long id,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    /**
     * 批量删除问卷
     */
    int batchDeleteQuestionnaires(
            @Param("ids") List<Long> ids,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    /**
     * 删除问卷所有题目
     */
    int deleteQuestionsByQuestionnaireId(@Param("questionnaireId") Long questionnaireId);

    /**
     * 删除问卷所有选项
     */
    int deleteOptionsByQuestionnaireId(@Param("questionnaireId") Long questionnaireId);

    /**
     * 插入问卷题目
     */
    int insertQuestion(@Param("question") QuestionnaireQuestionPO question);

    /**
     * 插入问卷选项
     */
    int insertOption(@Param("option") QuestionnaireOptionPO option);
}
