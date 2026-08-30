package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.InfoArticleVO;
import org.flowengine.community.application.info.service.InfoInteractionService;
import org.flowengine.community.infrastructure.info.mapper.*;
import org.flowengine.community.infrastructure.info.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 信息互动服务实现
 * <p>
 * 点赞/收藏/阅读均为幂等操作：先查唯一键记录（article_id + user_id 唯一索引），
 * 存在则取消并原子递减计数，不存在则新增并原子递增，避免并发重复计数。
 *
 * @author flowengine
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InfoInteractionServiceImpl implements InfoInteractionService {

    private final InfoArticleMapper articleMapper;
    private final InfoArticleLikeMapper likeMapper;
    private final InfoArticleCollectionMapper collectionMapper;
    private final InfoArticleReadMapper readMapper;
    private final InfoNoticeMapper noticeMapper;

    /** 我的收藏单页上限 */
    private static final int MAX_PAGE_SIZE = 50;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int toggleLike(Long articleId, String userId, String userName) {
        checkUser(userId);
        InfoArticleLikePO exists = findLike(articleId, userId);
        if (exists != null) {
            // 已赞 -> 取消
            likeMapper.deleteById(exists.getId());
            articleMapper.decrementLikeCount(articleId);
            return 0;
        }
        // 未赞 -> 新增
        InfoArticleLikePO like = new InfoArticleLikePO();
        like.setId(IdUtil.getSnowflakeNextId());
        like.setArticleId(String.valueOf(articleId));
        like.setUserId(userId);
        like.setUserName(userName);
        like.setCreateTime(LocalDateTime.now());
        like.setCreateBy(userId);
        like.setDelFlag("0");
        likeMapper.insert(like);
        articleMapper.incrementLikeCount(articleId);
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int toggleCollect(Long articleId, String userId, String userName) {
        checkUser(userId);
        InfoArticleCollectionPO exists = findCollection(articleId, userId);
        if (exists != null) {
            collectionMapper.deleteById(exists.getId());
            return 0;
        }
        InfoArticleCollectionPO collection = new InfoArticleCollectionPO();
        collection.setId(IdUtil.getSnowflakeNextId());
        collection.setArticleId(String.valueOf(articleId));
        collection.setUserId(userId);
        collection.setUserName(userName);
        collection.setCreateTime(LocalDateTime.now());
        collection.setCreateBy(userId);
        collection.setDelFlag("0");
        collectionMapper.insert(collection);
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean recordRead(Long articleId, String userId) {
        // 未登录不记录阅读流水（仅计数在 Controller 侧统一处理）
        if (StrUtil.isBlank(userId)) {
            return false;
        }
        InfoArticleReadPO exists = readMapper.selectOne(
            new LambdaQueryWrapper<InfoArticleReadPO>()
                .eq(InfoArticleReadPO::getArticleId, String.valueOf(articleId))
                .eq(InfoArticleReadPO::getUserId, userId)
                .last("LIMIT 1"));
        if (exists != null) {
            return false;
        }
        InfoArticleReadPO read = new InfoArticleReadPO();
        read.setId(IdUtil.getSnowflakeNextId());
        read.setArticleId(String.valueOf(articleId));
        read.setUserId(userId);
        read.setReadTime(LocalDateTime.now());
        read.setCreateBy(userId);
        read.setCreateTime(LocalDateTime.now());
        read.setDelFlag("0");
        readMapper.insert(read);
        articleMapper.incrementReadCount(articleId);
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> myCollections(String userId, int pageNo, int pageSize) {
        pageNo = Math.max(pageNo, 1);
        pageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);

        // 收藏记录分页（按收藏时间倒序）
        List<InfoArticleCollectionPO> collections = collectionMapper.selectList(
            new LambdaQueryWrapper<InfoArticleCollectionPO>()
                .eq(InfoArticleCollectionPO::getUserId, userId)
                .orderByDesc(InfoArticleCollectionPO::getCreateTime)
                .last("LIMIT " + pageSize + " OFFSET " + (pageNo - 1) * pageSize));
        long total = collectionMapper.selectCount(
            new LambdaQueryWrapper<InfoArticleCollectionPO>()
                .eq(InfoArticleCollectionPO::getUserId, userId));

        // 按收藏顺序回填文章详情（逐条出库：收藏量有限，列表展示精简字段）
        List<InfoArticleVO> list = collections.stream().map(c -> {
            InfoArticlePO article = articleMapper.selectById(c.getArticleId());
            if (article == null) {
                return null;
            }
            InfoArticleVO vo = new InfoArticleVO();
            BeanUtil.copyProperties(article, vo);
            return vo;
        }).filter(Objects::nonNull).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoNoticePO> listNotice(String targetUserId) {
        // 个人消息 + 全员公告（targetUserId 为空串表示全员），按时间倒序
        return noticeMapper.selectList(
            new LambdaQueryWrapper<InfoNoticePO>()
                .and(w -> w.eq(InfoNoticePO::getTargetUserId, StrUtil.blankToDefault(targetUserId, ""))
                    .or().eq(InfoNoticePO::getTargetUserId, ""))
                .orderByDesc(InfoNoticePO::getCreateTime)
                .last("LIMIT 50"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markNoticeRead(Long noticeId, String targetUserId) {
        InfoNoticePO notice = noticeMapper.selectById(noticeId);
        if (notice == null) {
            return;
        }
        // 仅本人可标记自己的消息已读
        if (StrUtil.isNotBlank(notice.getTargetUserId())
            && !notice.getTargetUserId().equals(targetUserId)) {
            throw new ServiceException("无权操作该消息");
        }
        InfoNoticePO update = new InfoNoticePO();
        update.setId(noticeId);
        update.setIsRead("1");
        update.setReadTime(LocalDateTime.now());
        update.setUpdateBy(targetUserId);
        update.setUpdateTime(LocalDateTime.now());
        noticeMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publishNotice(InfoNoticePO notice) {
        if (StrUtil.isBlank(notice.getTitle()) || StrUtil.isBlank(notice.getContent())) {
            throw new ServiceException("公告标题与内容不能为空");
        }
        notice.setId(IdUtil.getSnowflakeNextId());
        if (notice.getIsRead() == null) {
            notice.setIsRead("0");
        }
        // targetUserId 为空表示全员公告
        if (notice.getTargetUserId() == null) {
            notice.setTargetUserId("");
        }
        LocalDateTime now = LocalDateTime.now();
        notice.setCreateTime(now);
        notice.setUpdateTime(now);
        notice.setDelFlag("0");
        noticeMapper.insert(notice);
        return notice.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadNoticeCount(String targetUserId) {
        Long count = noticeMapper.selectCount(
            new LambdaQueryWrapper<InfoNoticePO>()
                .and(w -> w.eq(InfoNoticePO::getTargetUserId, StrUtil.blankToDefault(targetUserId, ""))
                    .or().eq(InfoNoticePO::getTargetUserId, ""))
                .eq(InfoNoticePO::getIsRead, "0"));
        return count == null ? 0 : count;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getColumnCounts(List<String> columnIds, String currentUserId, String videoFlag) {
        if (columnIds == null || columnIds.isEmpty()) {
            return Collections.emptyList();
        }
        return articleMapper.selectColumnCounts(columnIds, currentUserId, videoFlag);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getClassCounts(List<String> classIds, String currentUserId, String videoFlag) {
        if (classIds == null || classIds.isEmpty()) {
            return Collections.emptyList();
        }
        return articleMapper.selectClassCounts(classIds, currentUserId, videoFlag);
    }

    // ==================== 私有辅助方法 ====================

    private void checkUser(String userId) {
        if (StrUtil.isBlank(userId)) {
            throw new ServiceException("请先登录");
        }
    }

    private InfoArticleLikePO findLike(Long articleId, String userId) {
        return likeMapper.selectOne(
            new LambdaQueryWrapper<InfoArticleLikePO>()
                .eq(InfoArticleLikePO::getArticleId, String.valueOf(articleId))
                .eq(InfoArticleLikePO::getUserId, userId)
                .last("LIMIT 1"));
    }

    private InfoArticleCollectionPO findCollection(Long articleId, String userId) {
        return collectionMapper.selectOne(
            new LambdaQueryWrapper<InfoArticleCollectionPO>()
                .eq(InfoArticleCollectionPO::getArticleId, String.valueOf(articleId))
                .eq(InfoArticleCollectionPO::getUserId, userId)
                .last("LIMIT 1"));
    }
}