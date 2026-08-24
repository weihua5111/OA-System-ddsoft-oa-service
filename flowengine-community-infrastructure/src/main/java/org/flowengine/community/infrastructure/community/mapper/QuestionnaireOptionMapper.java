package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireOptionPO;

import java.util.List;

/**
 * 问卷选项Mapper
 */
@Mapper
public interface QuestionnaireOptionMapper extends BaseMapper<QuestionnaireOptionPO> {

    /**
     * 插入问卷选项
     */
    int insertOption(@Param("option") QuestionnaireOptionPO option);

    /**
     * 根据题目ID查询选项
     */
    List<QuestionnaireOptionPO> selectByQuestionId(@Param("questionId") Long questionId);

    /**
     * 根据题目ID删除选项
     */
    int deleteByQuestionId(@Param("questionId") Long questionId);

    /**
     * 原子递增选择次数
     */
    int incrementSelectCount(@Param("id") Long id);

    /**
     * 更新问卷选项
     */
    int updateOption(@Param("option") QuestionnaireOptionPO option);

    /**
     * 根据ID删除选项
     */
    int deleteOption(@Param("id") Long id);
}
