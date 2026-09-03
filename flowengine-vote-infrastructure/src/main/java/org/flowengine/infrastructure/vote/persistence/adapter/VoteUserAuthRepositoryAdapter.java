package org.flowengine.infrastructure.vote.persistence.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.vote.aggregate.VoteAuthUser;
import org.flowengine.domain.repository.vote.VoteUserAuthRepository;
import org.flowengine.infrastructure.vote.persistence.VoteMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 投票用户权限仓储适配器（DDD Infrastructure 层）
 * <p>
 * 复用 {@link VoteMapper} 中的 vote_user 相关方法（addVoteUser/deleteAllVoteUser/getAuthUserList
 * /isUserAuthEdit/isUserAuthVote/findUserVoteState/getVoteAnswerList）。
 * 之所以把全部方法都收口在本适配器，是为了把 application 层对 {@code voteMapper} 的依赖清零。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class VoteUserAuthRepositoryAdapter implements VoteUserAuthRepository {

    private final VoteMapper voteMapper;

    @Override
    public int addVoteUser(Long voteId, Long userId) {
        return voteMapper.addVoteUser(voteId, userId);
    }

    @Override
    public int deleteAllVoteUser(Long voteId) {
        return voteMapper.deleteAllVoteUser(voteId);
    }

    @Override
    public List<VoteAuthUser> getAuthUserList(Long voteId) {
        return voteMapper.getAuthUserList(voteId).stream()
                .map(map -> VoteAuthUser.builder()
                        .id(toLong(map.get("id")))
                        .name(asString(map.get("name")))
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public int isUserAuthEdit(Long voteId, Long userId) {
        return voteMapper.isUserAuthEdit(voteId, userId);
    }

    @Override
    public int isUserAuthVote(Long voteId, Long userId) {
        return voteMapper.isUserAuthVote(voteId, userId);
    }

    @Override
    public int findUserVoteState(Long userId, Long voteId) {
        return voteMapper.findUserVoteState(userId, voteId);
    }

    @Override
    public List<String> getVoteAnswerList(Long voteId, Long userId) {
        return voteMapper.getVoteAnswerList(voteId, userId).stream()
                .map(map -> asString(map.get("answer")))
                .collect(Collectors.toList());
    }

    private static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }

    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }
}