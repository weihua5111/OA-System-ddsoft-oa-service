package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionScorePO;
import java.util.List;

/**
 * 意见评分Mapper接口
 */
@Mapper
public interface OpinionScoreMapper extends BaseMapper<OpinionScorePO> {

    /**
     * 根据意见ID查询评分列表
     */
    @Select("SELECT * FROM fe_workflow_opinion_score WHERE opinion_id = #{opinionId} AND del_flag = 0 ORDER BY create_time DESC")
    List<OpinionScorePO> selectByOpinionId(@Param("opinionId") String opinionId);

    /**
     * 查询用户对意见的评分
     */
    @Select("SELECT * FROM fe_workflow_opinion_score WHERE opinion_id = #{opinionId} AND user_id = #{userId} AND del_flag = 0 LIMIT 1")
    OpinionScorePO selectByOpinionIdAndUserId(@Param("opinionId") String opinionId, @Param("userId") Long userId);

    /**
     * 统计意见的平均评分
     */
    @Select("SELECT AVG(score) FROM fe_workflow_opinion_score WHERE opinion_id = #{opinionId} AND del_flag = 0")
    Double getAverageScore(@Param("opinionId") String opinionId);

    /**
     * 统计意见的评分数量
     */
    @Select("SELECT COUNT(*) FROM fe_workflow_opinion_score WHERE opinion_id = #{opinionId} AND del_flag = 0")
    int countByOpinionId(@Param("opinionId") String opinionId);
}
