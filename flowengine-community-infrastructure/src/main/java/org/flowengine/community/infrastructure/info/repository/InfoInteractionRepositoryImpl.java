package org.flowengine.community.infrastructure.info.repository;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.info.aggregate.InfoArticle;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleCollection;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleLike;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleRead;
import org.flowengine.community.domain.model.info.aggregate.InfoNotice;
import org.flowengine.community.domain.model.info.aggregate.InfoNoticeRead;
import org.flowengine.community.domain.repository.info.InfoInteractionRepository;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleCollectionMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleLikeMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReadMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoNoticeMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoNoticeReadMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 信息互动仓储实现。Wrapper/PO 与 SQL 原样迁入，行为与旧 InfoInteractionServiceImpl 一致。
 */
@Repository
@RequiredArgsConstructor
public class InfoInteractionRepositoryImpl implements InfoInteractionRepository {

    private final InfoArticleMapper articleMapper;
    private final InfoArticleLikeMapper likeMapper;
    private final InfoArticleCollectionMapper collectionMapper;
    private final InfoArticleReadMapper readMapper;
    private final InfoNoticeMapper noticeMapper;
    private final InfoNoticeReadMapper noticeReadMapper;

    @Override
    public InfoArticleLike findLike(Long articleId, String userId) {
        return like(likeMapper.selectOne(new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoArticleLikePO>()
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticleLikePO::getArticleId, String.valueOf(articleId))
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticleLikePO::getUserId, userId)
                .last("LIMIT 1")));
    }

    private InfoArticleLike like(org.flowengine.community.infrastructure.info.persistence.InfoArticleLikePO po) {
        return po == null ? null : BeanUtil.copyProperties(po, InfoArticleLike.class);
    }

    @Override
    public void insertLike(InfoArticleLike like) {
        likeMapper.insert(BeanUtil.copyProperties(like, org.flowengine.community.infrastructure.info.persistence.InfoArticleLikePO.class));
    }

    @Override
    public void deleteLike(Long id) {
        likeMapper.deleteById(id);
    }

    @Override
    public void incrementLikeCount(Long articleId) {
        articleMapper.incrementLikeCount(articleId);
    }

    @Override
    public void decrementLikeCount(Long articleId) {
        articleMapper.decrementLikeCount(articleId);
    }

    @Override
    public InfoArticleCollection findCollection(Long articleId, String userId) {
        return collection(collectionMapper.selectOne(new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO>()
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO::getArticleId, String.valueOf(articleId))
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO::getUserId, userId)
                .last("LIMIT 1")));
    }

    private InfoArticleCollection collection(org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO po) {
        return po == null ? null : BeanUtil.copyProperties(po, InfoArticleCollection.class);
    }

    @Override
    public void insertCollection(InfoArticleCollection collection) {
        collectionMapper.insert(BeanUtil.copyProperties(collection, org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO.class));
    }

    @Override
    public void deleteCollection(Long id) {
        collectionMapper.deleteById(id);
    }

    @Override
    public List<InfoArticleCollection> findCollections(String userId, int offset, int limit) {
        return collectionMapper.selectList(new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO>()
                        .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO::getUserId, userId)
                        .orderByDesc(org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO::getCreateTime)
                        .last("LIMIT " + limit + " OFFSET " + offset))
                .stream().map(this::collection).toList();
    }

    @Override
    public long countCollections(String userId) {
        Long count = collectionMapper.selectCount(new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO>()
                .eq(org.flowengine.community.infrastructure.info.persistence.InfoArticleCollectionPO::getUserId, userId));
        return count == null ? 0 : count;
    }

    @Override
    public void insertRead(InfoArticleRead read) {
        readMapper.insert(BeanUtil.copyProperties(read, org.flowengine.community.infrastructure.info.persistence.InfoArticleReadPO.class));
    }

    @Override
    public void incrementReadCount(Long articleId) {
        articleMapper.incrementReadCount(articleId);
    }

    @Override
    public List<InfoArticle> findArticlesByIds(List<Long> ids) {
        return articleMapper.selectByIds(ids).stream()
                .map(po -> BeanUtil.copyProperties(po, InfoArticle.class)).toList();
    }

    @Override
    public List<InfoNotice> listNotice(String currentUserId, int limit) {
        String current = currentUserId == null ? "" : currentUserId;
        return noticeMapper.selectList(new LambdaQueryWrapper<InfoNoticePO>()
                        .and(w -> w.eq(InfoNoticePO::getTargetUserId, current).or().eq(InfoNoticePO::getTargetUserId, ""))
                        .orderByDesc(InfoNoticePO::getCreateTime)
                        .last("LIMIT " + limit))
                .stream().map(po -> BeanUtil.copyProperties(po, InfoNotice.class)).toList();
    }

    @Override
    public InfoNotice findNoticeById(Long id) {
        InfoNoticePO po = noticeMapper.selectById(id);
        return po == null ? null : BeanUtil.copyProperties(po, InfoNotice.class);
    }

    @Override
    public void insertNotice(InfoNotice notice) {
        noticeMapper.insert(BeanUtil.copyProperties(notice, InfoNoticePO.class));
    }

    @Override
    public void updateNotice(InfoNotice notice) {
        noticeMapper.updateById(BeanUtil.copyProperties(notice, InfoNoticePO.class));
    }

    @Override
    public void deleteNotice(Long id) {
        noticeMapper.deleteById(id);
    }

    @Override
    public long countNoticePage(Map<String, Object> params) {
        return noticeMapper.selectNoticePageCount(params);
    }

    @Override
    public List<Map<String, Object>> selectNoticePage(Map<String, Object> params) {
        return noticeMapper.selectNoticePage(params);
    }

    @Override
    public long countUnreadNotice(String targetUserId) {
        Long count = noticeMapper.selectCount(new LambdaQueryWrapper<InfoNoticePO>()
                .eq(InfoNoticePO::getTargetUserId, targetUserId)
                .eq(InfoNoticePO::getIsRead, "0"));
        return count == null ? 0 : count;
    }

    @Override
    public long countBroadcastUnread(String targetUserId) {
        return noticeMapper.selectBroadcastUnreadCount(targetUserId);
    }

    @Override
    public Map<Long, LocalDateTime> findBroadcastReads(List<Long> noticeIds, String userId) {
        List<org.flowengine.community.infrastructure.info.persistence.InfoNoticeReadPO> rows = noticeReadMapper.selectList(
                new LambdaQueryWrapper<org.flowengine.community.infrastructure.info.persistence.InfoNoticeReadPO>()
                        .in(org.flowengine.community.infrastructure.info.persistence.InfoNoticeReadPO::getNoticeId, noticeIds)
                        .eq(org.flowengine.community.infrastructure.info.persistence.InfoNoticeReadPO::getUserId, userId));
        Map<Long, LocalDateTime> result = new HashMap<>(rows.size());
        for (org.flowengine.community.infrastructure.info.persistence.InfoNoticeReadPO row : rows) {
            result.put(row.getNoticeId(), row.getReadTime());
        }
        return result;
    }

    @Override
    public void insertNoticeRead(InfoNoticeRead read) {
        noticeReadMapper.insert(BeanUtil.copyProperties(read, org.flowengine.community.infrastructure.info.persistence.InfoNoticeReadPO.class));
    }

    @Override
    public List<Map<String, Object>> getColumnCounts(List<String> columnIds, String currentUserId) {
        return articleMapper.selectColumnCounts(columnIds, currentUserId);
    }

    @Override
    public List<Map<String, Object>> getClassCounts(List<String> classIds, String currentUserId) {
        return articleMapper.selectClassCounts(classIds, currentUserId);
    }
}
