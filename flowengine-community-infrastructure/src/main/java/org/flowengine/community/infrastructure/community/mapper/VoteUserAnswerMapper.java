package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.community.infrastructure.community.persistence.VoteUserAnswerPO;

import java.util.List;
import java.util.Map;

/**
 * 投票用户答案Mapper
 * <p>
 * 高性能设计：
 * - SQL分页（禁止内存分页）
 * - 复合索引优化
 */
@Mapper
public interface VoteUserAnswerMapper extends BaseMapper<VoteUserAnswerPO> {

    /**
     * 通过投票ID和用户ID查询投票答案
     *
     * @param voteId 投票ID
     * @param userId 用户ID
     * @return 投票答案列表
     */
    List<VoteUserAnswerPO> selectAnswerListByVoteIdAndUserId(
            @Param("voteId") String voteId,
            @Param("userId") String userId);

    /**
     * 通过投票ID和用户ID统计投票次数
     *
     * @param voteId 投票ID
     * @param userId 用户ID
     * @return 投票次数
     */
    int countByVoteIdAndUserId(
            @Param("voteId") String voteId,
            @Param("userId") String userId);

    /**
     * 通过投票选项ID统计投票次数
     *
     * @param voteListId 投票选项ID
     * @return 投票次数
     */
    @Select("SELECT COUNT(*) FROM vote_user_answer WHERE vote_list_id = #{voteListId} AND del_flag = '0'")
    int countByVoteListId(@Param("voteListId") Long voteListId);

    /**
     * 通过投票ID统计投票用户数（去重）
     *
     * @param voteId 投票ID
     * @return 去重后的用户数
     */
    @Select("SELECT COUNT(DISTINCT user_id) FROM vote_user_answer WHERE vote_id = #{voteId} AND del_flag = '0'")
    int countDistinctUsersByVoteId(@Param("voteId") String voteId);

    /**
     * 通过投票ID和用户ID查询已投票的选项ID列表
     *
     * @param voteId 投票ID
     * @param userId 用户ID
     * @return 已投票的选项ID列表
     */
    @Select("SELECT DISTINCT vote_list_id FROM vote_user_answer " +
            "WHERE vote_id = #{voteId} AND user_id = #{userId} AND del_flag = '0'")
    List<Long> selectVotedItemIdsByVoteIdAndUserId(@Param("voteId") String voteId, @Param("userId") String userId);

    /**
     * 通过投票ID删除用户答案
     *
     * @param voteId 投票ID
     * @return 删除行数
     */
    int deleteByVoteId(@Param("voteId") String voteId);

    /**
     * 查询投票参与人员列表
     *
     * @param voteId 投票ID
     * @param offset 偏移量
     * @param limit 每页条数
     * @return 参与人员列表
     */
    List<Map<String, Object>> selectParticipantsByVoteId(
            @Param("voteId") String voteId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计投票参与人员数
     *
     * @param voteId 投票ID
     * @return 参与人员数
     */
    int countParticipantsByVoteId(@Param("voteId") String voteId);
}
