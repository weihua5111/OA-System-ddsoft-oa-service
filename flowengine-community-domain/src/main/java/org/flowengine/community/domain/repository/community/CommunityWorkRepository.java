package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.CollectedWork;
import org.flowengine.community.domain.model.community.aggregate.CollectedWorkChapter;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityWorkRepository（domain 端口）。 */
public interface CommunityWorkRepository {

    PageResult<CollectedWork> selectWorkPublicPage(PageRequest page, String keyword, String category, String userId, String status);
    PageResult<CollectedWork> selectWorkMyPage(PageRequest page, String userId, String keyword, String status);
    CollectedWork selectWorkDetailById(Long id);
    int countByUserId(String userId);
    int incrementViewCount(Long id);
    int incrementCollectCount(Long id);
    int decrementCollectCount(Long id);
    int deleteWork(Long id, String userId);
    int updateScoreAvg(Long id, java.math.BigDecimal scoreAvg, int scoreCount);
    int updateChapterCount(Long id, int chapterCount);
    PageResult<CollectedWorkChapter> selectChapterList(PageRequest page, Long workId, String status);
    CollectedWorkChapter selectChapterById(Long id);
    int countByWorkId(Long workId);
    int sumWordCountByWorkId(Long workId);
    int incrementReadCount(Long id);
    int incrementLikeCount(Long id);
    int deleteChapter(Long id, String userId);
    int getMaxSortOrder(Long workId);

    // ===== 实体级通用持久化能力（由 infrastructure 适配器实现） =====
    int updateWorkById(CollectedWork entity);
    int insertWork(CollectedWork entity);
    int updateChapterById(CollectedWorkChapter entity);
    int insertChapter(CollectedWorkChapter entity);
}
