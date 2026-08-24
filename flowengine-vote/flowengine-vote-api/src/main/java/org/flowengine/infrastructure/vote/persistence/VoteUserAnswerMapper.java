package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

/**
 * 20260417-用户投票答案 Mapper接口
 */
public interface VoteUserAnswerMapper extends BaseMapper<VoteUserAnswerPO> {

    /**
     * 根据选项ID查询用户答案列表
     */
    java.util.List<VoteUserAnswerPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 统计投票选项的总投票人数（去重用户）
     */
    int countDistinctUser(@Param("parentId") Long parentId);
}
