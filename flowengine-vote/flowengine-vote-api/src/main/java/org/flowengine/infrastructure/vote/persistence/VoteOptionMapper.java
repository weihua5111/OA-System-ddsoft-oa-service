package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 20260417-投票选项 Mapper接口
 */
public interface VoteOptionMapper extends BaseMapper<VoteOptionPO> {

    /**
     * 根据投票ID查询选项列表
     */
    List<VoteOptionPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据投票ID删除选项
     */
    int deleteByParentId(@Param("parentId") Long parentId);
}
