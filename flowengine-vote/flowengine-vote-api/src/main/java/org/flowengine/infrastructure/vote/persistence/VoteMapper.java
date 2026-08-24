package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 20260417-投票 Mapper接口
 */
public interface VoteMapper extends BaseMapper<VotePO> {

    /**
     * 分页查询投票列表
     */
    IPage<VotePO> selectVotePage(Page<VotePO> page, @Param("title") String title,
                                  @Param("state") Integer state, @Param("createUser") String createUser);

    /**
     * 根据ID查询投票（包含选项）
     */
    VotePO selectVoteById(@Param("id") Long id);

    /**
     * 查询我发起的投票
     */
    IPage<VotePO> selectMyCreateVote(Page<VotePO> page, @Param("createUser") String createUser);

    /**
     * 查询我要参与的投票
     */
    IPage<VotePO> selectMyParticipateVote(Page<VotePO> page, @Param("userId") Long userId,
                                          @Param("submitState") String submitState);

    /**
     * 添加投票用户权限
     */
    int addVoteUser(@Param("voteId") Long voteId, @Param("userId") Long userId);

    /**
     * 删除投票的所有用户权限
     */
    int deleteAllVoteUser(@Param("voteId") Long voteId);

    /**
     * 获取投票的用户权限列表
     */
    List<Map<String, Object>> getAuthUserList(@Param("voteId") Long voteId);

    /**
     * 查询用户是否对投票有编辑权限
     */
    int isUserAuthEdit(@Param("voteId") Long voteId, @Param("userId") Long userId);

    /**
     * 查询用户是否对投票有投票权限
     */
    int isUserAuthVote(@Param("voteId") Long voteId, @Param("userId") Long userId);

    /**
     * 保存用户投票结果
     */
    int saveUserVoteResult(@Param("optionId") Long optionId, @Param("userId") Long userId, @Param("answer") String answer);

    /**
     * 查询用户是否已投票
     */
    int findUserVoteState(@Param("userId") Long userId, @Param("voteId") Long voteId);

    /**
     * 查询今天已投票次数
     */
    int findTodayVoteNum(@Param("userId") Long userId, @Param("voteId") Long voteId);

    /**
     * 获取投票答案列表
     */
    List<Map<String, Object>> getVoteAnswerList(@Param("voteId") Long voteId, @Param("userId") Long userId);

    /**
     * 获取投票选项的总人数
     */
    int getVoteUserNum(@Param("optionId") Long optionId);

    /**
     * 更新投票状态
     */
    int updateVoteState(@Param("voteId") Long voteId, @Param("state") Integer state);

    /**
     * 更新所有已开始的投票
     */
    int updateAllStartVote();

    /**
     * 更新所有已结束的投票
     */
    int updateAllEndVote();

    /**
     * 根据活动ID查询未结束的投票
     */
    VotePO findActiveVoteByActivityId(@Param("activityId") String activityId);

    /**
     * 删除投票
     */
    int deleteById(@Param("voteId") Long voteId);
}
