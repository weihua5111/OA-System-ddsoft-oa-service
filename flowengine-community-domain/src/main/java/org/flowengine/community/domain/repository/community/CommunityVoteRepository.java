package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Vote;
import org.flowengine.community.domain.model.community.aggregate.VoteList;
import org.flowengine.community.domain.model.community.aggregate.VoteUserAnswer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityVoteRepository（domain 端口）。 */
public interface CommunityVoteRepository {

    List<Map<String, Object>> selectVoteList(String keyword, Integer state, int offset, int limit);
    int selectVoteListCount(String keyword, Integer state);
    List<Map<String, Object>> selectMyParticipateVote(String userId, String keyword, int offset, int limit);
    int countMyParticipateVote(String userId);
    int countMyParticipateVoteByKeyword(String userId, String keyword);
    List<Map<String, Object>> selectMyAlreadyParticipateVote(String userId, String keyword, int offset, int limit);
    int countMyAlreadyParticipateVote(String userId);
    int countMyAlreadyParticipateVoteByKeyword(String userId, String keyword);
    List<Map<String, Object>> selectMyCreateVote(String userId, String keyword, int offset, int limit);
    int countMyCreateVote(String userId);
    int countMyCreateVoteByKeyword(String userId, String keyword);
    List<Map<String, Object>> selectHomeMyParticipate(String userId, int offset, int limit);
    int countHomeMyParticipate(String userId);
    List<Map<String, Object>> selectHomeMyCreate(String userId, int offset, int limit);
    int countHomeMyCreate(String userId);
    List<Map<String, Object>> selectActiveVotes(LocalDateTime now);
    int updateAllStartVote();
    int updateAllEndVote();
    int incrementVoteCount(Long id);
    int incrementVoteItemCount(Long id);
    int incrementParticipants(Long id);
    int decrementParticipants(Long id);
    int updateVoteState(Long id, Integer state);
    int selectVoteCount(Integer state);
    List<VoteList> selectByVoteId(String voteId);
    int deleteByVoteId(String voteId);
    int deleteVoteAnswersByVoteId(String voteId);
    int decrementVoteCount(Long id);
    List<VoteUserAnswer> selectAnswerListByVoteIdAndUserId(String voteId, String userId);
    int countByVoteIdAndUserId(String voteId, String userId);
    int countByVoteListId(Long voteListId);
    int countDistinctUsersByVoteId(String voteId);
    List<Long> selectVotedItemIdsByVoteIdAndUserId(String voteId, String userId);
    List<Map<String, Object>> selectParticipantsByVoteId(String voteId, int offset, int limit);
    int countParticipantsByVoteId(String voteId);

    // ===== 实体级通用持久化能力（由 infrastructure 适配器实现） =====
    Vote selectVoteById(Long id);
    int insertVote(Vote entity);
    int insertVoteItem(VoteList entity);
    int updateVoteById(Vote entity);
    int deleteVoteById(Long id);
    int insertVoteAnswer(VoteUserAnswer entity);
}
