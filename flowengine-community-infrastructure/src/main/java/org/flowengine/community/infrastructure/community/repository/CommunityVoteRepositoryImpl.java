package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityVoteRepository;
import org.flowengine.community.domain.model.community.aggregate.VoteList;
import org.flowengine.community.domain.model.community.aggregate.VoteUserAnswer;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.Vote;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityVoteRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class CommunityVoteRepositoryImpl implements CommunityVoteRepository {

    private final org.flowengine.community.infrastructure.community.mapper.VoteMapper voteMapper;
    private final org.flowengine.community.infrastructure.community.mapper.VoteListMapper voteListMapper;
    private final org.flowengine.community.infrastructure.community.mapper.VoteUserAnswerMapper voteUserAnswerMapper;

    @Override
    public List<Map<String, Object>> selectVoteList(String keyword, Integer state, int offset, int limit) {
        return voteMapper.selectVoteList(keyword, state, offset, limit);
    }

    @Override
    public int selectVoteListCount(String keyword, Integer state) {
        return voteMapper.selectVoteListCount(keyword, state);
    }

    @Override
    public List<Map<String, Object>> selectMyParticipateVote(String userId, String keyword, int offset, int limit) {
        return voteMapper.selectMyParticipateVote(userId, keyword, offset, limit);
    }

    @Override
    public int countMyParticipateVote(String userId) {
        return voteMapper.countMyParticipateVote(userId);
    }

    @Override
    public int countMyParticipateVoteByKeyword(String userId, String keyword) {
        return voteMapper.countMyParticipateVoteByKeyword(userId, keyword);
    }

    @Override
    public List<Map<String, Object>> selectMyAlreadyParticipateVote(String userId, String keyword, int offset, int limit) {
        return voteMapper.selectMyAlreadyParticipateVote(userId, keyword, offset, limit);
    }

    @Override
    public int countMyAlreadyParticipateVote(String userId) {
        return voteMapper.countMyAlreadyParticipateVote(userId);
    }

    @Override
    public int countMyAlreadyParticipateVoteByKeyword(String userId, String keyword) {
        return voteMapper.countMyAlreadyParticipateVoteByKeyword(userId, keyword);
    }

    @Override
    public List<Map<String, Object>> selectMyCreateVote(String userId, String keyword, int offset, int limit) {
        return voteMapper.selectMyCreateVote(userId, keyword, offset, limit);
    }

    @Override
    public int countMyCreateVote(String userId) {
        return voteMapper.countMyCreateVote(userId);
    }

    @Override
    public int countMyCreateVoteByKeyword(String userId, String keyword) {
        return voteMapper.countMyCreateVoteByKeyword(userId, keyword);
    }

    @Override
    public List<Map<String, Object>> selectHomeMyParticipate(String userId, int offset, int limit) {
        return voteMapper.selectHomeMyParticipate(userId, offset, limit);
    }

    @Override
    public int countHomeMyParticipate(String userId) {
        return voteMapper.countHomeMyParticipate(userId);
    }

    @Override
    public List<Map<String, Object>> selectHomeMyCreate(String userId, int offset, int limit) {
        return voteMapper.selectHomeMyCreate(userId, offset, limit);
    }

    @Override
    public int countHomeMyCreate(String userId) {
        return voteMapper.countHomeMyCreate(userId);
    }

    @Override
    public List<Map<String, Object>> selectActiveVotes(LocalDateTime now) {
        return voteMapper.selectActiveVotes(now);
    }

    @Override
    public int updateAllStartVote() {
        return voteMapper.updateAllStartVote();
    }

    @Override
    public int updateAllEndVote() {
        return voteMapper.updateAllEndVote();
    }

    @Override
    public int incrementVoteCount(Long id) {
        return voteMapper.incrementVoteCount(id);
    }

    @Override
    public int incrementVoteItemCount(Long id) {
        return voteListMapper.incrementVoteCount(id);
    }

    @Override
    public int incrementParticipants(Long id) {
        return voteMapper.incrementParticipants(id);
    }

    @Override
    public int decrementParticipants(Long id) {
        return voteMapper.decrementParticipants(id);
    }

    @Override
    public int updateVoteState(Long id, Integer state) {
        return voteMapper.updateVoteState(id, state);
    }

    @Override
    public int selectVoteCount(Integer state) {
        return voteMapper.selectVoteCount(state);
    }

    @Override
    public List<VoteList> selectByVoteId(String voteId) {
        return voteListMapper.selectByVoteId(voteId).stream().map(x -> BeanUtil.copyProperties(x, VoteList.class)).toList();
    }

    @Override
    public int deleteByVoteId(String voteId) {
        return voteListMapper.deleteByVoteId(voteId);
    }

    @Override
    public int deleteVoteAnswersByVoteId(String voteId) {
        return voteUserAnswerMapper.deleteByVoteId(voteId);
    }

    @Override
    public int decrementVoteCount(Long id) {
        return voteListMapper.decrementVoteCount(id);
    }

    @Override
    public List<VoteUserAnswer> selectAnswerListByVoteIdAndUserId(String voteId, String userId) {
        return voteUserAnswerMapper.selectAnswerListByVoteIdAndUserId(voteId, userId).stream().map(x -> BeanUtil.copyProperties(x, VoteUserAnswer.class)).toList();
    }

    @Override
    public int countByVoteIdAndUserId(String voteId, String userId) {
        return voteUserAnswerMapper.countByVoteIdAndUserId(voteId, userId);
    }

    @Override
    public int countByVoteListId(Long voteListId) {
        return voteUserAnswerMapper.countByVoteListId(voteListId);
    }

    @Override
    public int countDistinctUsersByVoteId(String voteId) {
        return voteUserAnswerMapper.countDistinctUsersByVoteId(voteId);
    }

    @Override
    public List<Long> selectVotedItemIdsByVoteIdAndUserId(String voteId, String userId) {
        return voteUserAnswerMapper.selectVotedItemIdsByVoteIdAndUserId(voteId, userId);
    }

    @Override
    public List<Map<String, Object>> selectParticipantsByVoteId(String voteId, int offset, int limit) {
        return voteUserAnswerMapper.selectParticipantsByVoteId(voteId, offset, limit);
    }

    @Override
    public int countParticipantsByVoteId(String voteId) {
        return voteUserAnswerMapper.countParticipantsByVoteId(voteId);
    }

    // ===== 实体级通用持久化能力实现 =====
    @Override
    public Vote selectVoteById(Long id) {
        return BeanUtil.copyProperties(voteMapper.selectById(id), Vote.class);
    }

    @Override
    public int insertVote(Vote entity) {
        return voteMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.VotePO.class));
    }

    @Override
    public int insertVoteItem(VoteList entity) {
        return voteListMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.VoteListPO.class));
    }

    @Override
    public int updateVoteById(Vote entity) {
        return voteMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.VotePO.class));
    }

    @Override
    public int deleteVoteById(Long id) {
        return voteMapper.deleteById(id);
    }

    @Override
    public int insertVoteAnswer(VoteUserAnswer entity) {
        return voteUserAnswerMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.VoteUserAnswerPO.class));
    }

}
