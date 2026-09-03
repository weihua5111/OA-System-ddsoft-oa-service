package org.flowengine.domain.repository.vote;

import org.flowengine.domain.model.vote.aggregate.VoteUserAnswer;

import java.util.List;

/**
 * 投票用户答案仓储接口（DDD 端口）
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface VoteUserAnswerRepository {

    /**
     * 保存用户投票答案（多次投票按行累加）
     *
     * @return 受影响行数
     */
    int saveUserVoteResult(Long optionId, Long userId, String answer);

    /**
     * 统计某选项的去重投票人数
     */
    int countDistinctUser(Long optionId);

    /**
     * 按选项ID查询用户答案列表（用于最后的提交时间等）
     */
    List<VoteUserAnswer> selectByParentId(Long optionId);
}