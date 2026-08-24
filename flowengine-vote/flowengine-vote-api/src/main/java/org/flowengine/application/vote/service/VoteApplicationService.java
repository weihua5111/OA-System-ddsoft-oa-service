package org.flowengine.application.vote.service;

import org.flowengine.application.vote.dto.*;

import java.util.List;
import java.util.Map;

/**
 * 20260417-投票应用服务接口
 */
public interface VoteApplicationService {

    /**
     * 投票业务异常
     */
    class VoteException extends RuntimeException {
        public VoteException(String message) {
            super(message);
        }
    }

    /**
     * 保存投票（新增或更新）
     */
    Long saveVote(VoteSaveDTO dto, Long userId, String userName);

    /**
     * 获取投票详情（编辑时）
     */
    VoteVO getVoteForEdit(Long id);

    /**
     * 获取投票预览
     */
    VoteVO getVoteForPreview(Long id);

    /**
     * 分页查询投票列表
     */
    Map<String, Object> queryVotePage(VoteQueryDTO query);

    /**
     * 删除投票
     */
    boolean deleteVote(Long id);

    /**
     * 更新投票状态
     */
    boolean updateVoteState(Long id, Integer state, Long userId);

    /**
     * 保存用户投票结果
     */
    boolean saveUserVote(Long voteId, String optionIds, String results, Long userId);

    /**
     * 获取投票汇总（管理员查看）
     */
    VoteSummaryVO getVoteSummary(Long voteId);

    /**
     * 获取用户投票汇总
     */
    VoteSummaryVO getUserVoteSummary(Long voteId, Long userId);

    /**
     * 检查投票是否在有效时间内
     */
    boolean isVoteInTime(Long voteId);

    /**
     * 检查用户是否有投票权限
     */
    boolean checkUserVoteAuth(Long voteId, Long userId);

    /**
     * 检查用户是否已投票
     */
    boolean hasUserVoted(Long voteId, Long userId);

    /**
     * 获取首页角标统计
     */
    HomeTotalVO getHomeTotal(Long userId);

    /**
     * 获取我发起的投票列表
     */
    Map<String, Object> getMyCreateVotePage(VoteQueryDTO query, Long userId);

    /**
     * 获取我要参与的投票列表
     */
    Map<String, Object> getMyParticipateVotePage(VoteQueryDTO query, Long userId, String submitState);

    /**
     * 更新所有已开始的投票状态
     */
    void updateAllStartVote();

    /**
     * 批量删除投票
     */
    boolean batchDeleteVote(Long[] ids);
}
