package org.flowengine.infrastructure.vote.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.vote.aggregate.VoteUserAnswer;
import org.flowengine.domain.repository.vote.VoteUserAnswerRepository;
import org.flowengine.infrastructure.vote.persistence.VoteMapper;
import org.flowengine.infrastructure.vote.persistence.VoteUserAnswerMapper;
import org.flowengine.infrastructure.vote.persistence.VoteUserAnswerPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 投票用户答案仓储适配器（DDD Infrastructure 层）
 * <p>
 * {@code saveUserVoteResult} 实测定义在 {@link VoteMapper}（而非 {@link VoteUserAnswerMapper}），
 * 因此同时注入两个 Mapper。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class VoteUserAnswerRepositoryAdapter implements VoteUserAnswerRepository {

    private final VoteUserAnswerMapper answerMapper;
    private final VoteMapper voteMapper;

    @Override
    public int saveUserVoteResult(Long optionId, Long userId, String answer) {
        return voteMapper.saveUserVoteResult(optionId, userId, answer);
    }

    @Override
    public int countDistinctUser(Long optionId) {
        return answerMapper.countDistinctUser(optionId);
    }

    @Override
    public List<VoteUserAnswer> selectByParentId(Long optionId) {
        return answerMapper.selectByParentId(optionId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    private VoteUserAnswer toDomain(VoteUserAnswerPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, VoteUserAnswer.class);
    }
}