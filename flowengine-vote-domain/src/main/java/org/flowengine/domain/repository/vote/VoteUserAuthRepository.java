package org.flowengine.domain.repository.vote;

import org.flowengine.domain.model.vote.aggregate.VoteAuthUser;

import java.util.List;

/**
 * 投票用户权限仓储接口（DDD 端口）
 * <p>
 * 覆盖权限关系（vote_user 表）与单条授权用户查询，
 * 与 {@link VoteUserAuthRepository#getAuthUserList} 不同，{@code getAuthUserList} 需 join 用户表拿到用户名。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface VoteUserAuthRepository {

    /**
     * 增加一名投票授权用户
     */
    int addVoteUser(Long voteId, Long userId);

    /**
     * 删除某投票的全部授权用户关系
     */
    int deleteAllVoteUser(Long voteId);

    /**
     * 查询某投票的全部授权用户（含用户名称）
     */
    List<VoteAuthUser> getAuthUserList(Long voteId);

    /**
     * 查询用户在某投票上的可编辑权限（0/1）
     */
    int isUserAuthEdit(Long voteId, Long userId);

    /**
     * 查询用户是否被授权参与某投票（0/1）
     */
    int isUserAuthVote(Long voteId, Long userId);

    /**
     * 查询用户对某投票的参与状态（0/1）
     */
    int findUserVoteState(Long userId, Long voteId);

    /**
     * 查询用户对某投票的答案列表（每条记录的 {@code answer} 字段）
     */
    List<String> getVoteAnswerList(Long voteId, Long userId);
}