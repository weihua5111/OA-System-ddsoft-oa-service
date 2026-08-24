package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

/**
 * 20260417-投票用户权限 Mapper接口
 */
public interface VoteUserPOMapper extends BaseMapper<VoteUserPO> {

    /**
     * 删除投票的所有用户权限
     */
    int deleteByVoteId(@Param("parentId") Long parentId);
}
