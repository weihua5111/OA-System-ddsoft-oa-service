package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.community.infrastructure.community.persistence.VoteListPO;

import java.util.List;

/**
 * 投票选项Mapper
 * <p>
 * 高性能设计：
 * - SQL原子更新
 * - 复合索引优化
 */
@Mapper
public interface VoteListMapper extends BaseMapper<VoteListPO> {

    /**
     * 通过投票ID查询投票选项列表
     *
     * @param voteId 投票ID
     * @return 投票选项列表
     */
    List<VoteListPO> selectByVoteId(@Param("voteId") String voteId);

    /**
     * 通过投票ID删除投票选项
     *
     * @param voteId 投票ID
     * @return 删除行数
     */
    int deleteByVoteId(@Param("voteId") String voteId);

    /**
     * 原子递增选项投票数
     *
     * @param id 选项ID
     * @return 更新行数
     */
    @Update("UPDATE vote_list SET vote_count = COALESCE(vote_count, 0) + 1, " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int incrementVoteCount(@Param("id") Long id);

    /**
     * 原子递减选项投票数
     *
     * @param id 选项ID
     * @return 更新行数
     */
    @Update("UPDATE vote_list SET vote_count = GREATEST(0, COALESCE(vote_count, 0) - 1), " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int decrementVoteCount(@Param("id") Long id);
}
