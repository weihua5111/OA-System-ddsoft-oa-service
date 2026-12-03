package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityWorkRepository;
import org.flowengine.community.domain.model.community.aggregate.CollectedWork;
import org.flowengine.community.domain.model.community.aggregate.CollectedWorkChapter;
import org.flowengine.community.infrastructure.community.mapper.CollectedWorkChapterMapper;
import org.flowengine.community.infrastructure.community.mapper.CollectedWorkMapper;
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
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityWorkRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class CommunityWorkRepositoryImpl implements CommunityWorkRepository {

    private final org.flowengine.community.infrastructure.community.mapper.CollectedWorkMapper workMapper;
    private final org.flowengine.community.infrastructure.community.mapper.CollectedWorkChapterMapper chapterMapper;

    @Override
    public PageResult<CollectedWork> selectWorkPublicPage(PageRequest page, String keyword, String category, String userId, String status) {
        return CommunityPageConverter.toPageResult(
                workMapper.selectWorkPublicPage(CommunityPageConverter.toPage(page), keyword, category, userId, status),
                CollectedWork.class);
    }

    @Override
    public PageResult<CollectedWork> selectWorkMyPage(PageRequest page, String userId, String keyword, String status) {
        return CommunityPageConverter.toPageResult(
                workMapper.selectWorkMyPage(CommunityPageConverter.toPage(page), userId, keyword, status),
                CollectedWork.class);
    }

    @Override
    public CollectedWork selectWorkDetailById(Long id) {
        return BeanUtil.copyProperties(workMapper.selectWorkDetailById(id), CollectedWork.class);
    }

    @Override
    public int countByUserId(String userId) {
        return workMapper.countByUserId(userId);
    }

    @Override
    public int incrementViewCount(Long id) {
        return workMapper.incrementViewCount(id);
    }

    @Override
    public int incrementCollectCount(Long id) {
        return workMapper.incrementCollectCount(id);
    }

    @Override
    public int decrementCollectCount(Long id) {
        return workMapper.decrementCollectCount(id);
    }

    @Override
    public int deleteWork(Long id, String userId) {
        return workMapper.deleteWork(id, userId);
    }

    @Override
    public int updateScoreAvg(Long id, java.math.BigDecimal scoreAvg, int scoreCount) {
        return workMapper.updateScoreAvg(id, scoreAvg, scoreCount);
    }

    @Override
    public int updateChapterCount(Long id, int chapterCount) {
        return workMapper.updateChapterCount(id, chapterCount);
    }

    @Override
    public PageResult<CollectedWorkChapter> selectChapterList(PageRequest page, Long workId, String status) {
        return CommunityPageConverter.toPageResult(
                chapterMapper.selectChapterList(CommunityPageConverter.toPage(page), workId, status),
                CollectedWorkChapter.class);
    }

    @Override
    public CollectedWorkChapter selectChapterById(Long id) {
        return BeanUtil.copyProperties(chapterMapper.selectChapterById(id), CollectedWorkChapter.class);
    }

    @Override
    public int countByWorkId(Long workId) {
        return chapterMapper.countByWorkId(workId);
    }

    @Override
    public int sumWordCountByWorkId(Long workId) {
        return chapterMapper.sumWordCountByWorkId(workId);
    }

    @Override
    public int incrementReadCount(Long id) {
        return chapterMapper.incrementReadCount(id);
    }

    @Override
    public int incrementLikeCount(Long id) {
        return chapterMapper.incrementLikeCount(id);
    }

    @Override
    public int deleteChapter(Long id, String userId) {
        return chapterMapper.deleteChapter(id, userId);
    }

    @Override
    public int getMaxSortOrder(Long workId) {
        return chapterMapper.getMaxSortOrder(workId);
    }

    // ===== 实体级通用持久化能力实现 =====
    @Override
    public int updateWorkById(CollectedWork entity) {
        return workMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CollectedWorkPO.class));
    }

    @Override
    public int insertWork(CollectedWork entity) {
        return workMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CollectedWorkPO.class));
    }

    @Override
    public int updateChapterById(CollectedWorkChapter entity) {
        return chapterMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CollectedWorkChapterPO.class));
    }

    @Override
    public int insertChapter(CollectedWorkChapter entity) {
        return chapterMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CollectedWorkChapterPO.class));
    }

}
