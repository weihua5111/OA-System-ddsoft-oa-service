package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.InfoArticleVO;
import org.flowengine.community.application.info.dto.InfoNoticeVO;
import org.flowengine.community.application.info.service.InfoInteractionService;
import org.flowengine.community.infrastructure.info.mapper.*;
import org.flowengine.community.infrastructure.info.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 信息互动服务实现
 * <p>
 * 点赞/收藏为幂等操作：先查唯一键记录（article_id + user_id 唯一索引），
 * 存在则取消并原子递减计数，不存在则新增并原子递增，避免并发重复计数。
 * 阅读不同：每次点开都落一条流水并原子递增 read_count（20261106 起 (article_id, user_id)
 * 唯一索引已撤，详见 V20261106_03__info_article_read_per_open.sql），
 * 「阅读明细」因此是逐次累计的记录，第一次点开同样计入。
 * <p>
 * 公告已读分两种口径：个人消息（info_notice.target_user_id 有值）本来就是一人一行，
 * 本行 is_read 即该人的状态；全员公告（target_user_id 为空）一行服务多人，已读状态
 * 存在 info_notice_read 明细里（一人一条），任何人点开都不会改动别人的红点。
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
    private final InfoNoticeReadMapper noticeReadMapper;

    /** 分页单页上限（我的收藏 / 公告管理共用） */
    private static final int MAX_PAGE_SIZE = 50;

    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int toggleLike(Long articleId, String userId, String userName) {
        checkUser(userId);
        InfoArticleLikePO exists = findLike(articleId, userId);
        if (exists != null) {
            // 已赞 -> 取消（本表无 del_flag，走物理删除，唯一索引才能复用）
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
            // 已收藏 -> 取消（本表无 del_flag，走物理删除）
            collectionMapper.deleteById(exists.getId());
            return 0;
        }
        InfoArticleCollectionPO collection = new InfoArticleCollectionPO();
        collection.setId(IdUtil.getSnowflakeNextId());
        collection.setArticleId(String.valueOf(articleId));
        collection.setUserId(userId);
        collection.setUserName(userName);
        collection.setCreateTime(LocalDateTime.now());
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
        // 20261106：每次点开都记一条并累加阅读数。
        // 原先先查 (article_id, user_id) 唯一记录、已存在就 return false，
        // 同一人反复打开永远只有一条明细、阅读数恒为 1，与「阅读明细要累计」的口径不符。
        InfoArticleReadPO read = new InfoArticleReadPO();
        read.setId(IdUtil.getSnowflakeNextId());
        read.setArticleId(String.valueOf(articleId));
        read.setUserId(userId);
        read.setReadTime(LocalDateTime.now());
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

        // 按收藏顺序回填文章详情：一次 IN 取整页，原先逐条 selectById，pageSize=50 时一趟 50 次往返
        List<Long> articleIds = collections.stream()
            .map(c -> toLongId(c.getArticleId()))
            .filter(Objects::nonNull)
            .distinct()
            .toList();
        Map<Long, InfoArticlePO> articleById = articleIds.isEmpty()
            ? Map.of()
            : articleMapper.selectByIds(articleIds).stream()
                .collect(Collectors.toMap(InfoArticlePO::getId, article -> article, (left, right) -> left));
        List<InfoArticleVO> list = new ArrayList<>(collections.size());
        for (InfoArticleCollectionPO collection : collections) {
            Long id = toLongId(collection.getArticleId());
            InfoArticlePO article = id == null ? null : articleById.get(id);
            if (article == null) {
                // 收藏指向的文章已删除：跳过这条，不返回半截记录
                continue;
            }
            InfoArticleVO vo = new InfoArticleVO();
            BeanUtil.copyProperties(article, vo);
            list.add(vo);
        }

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoNoticeVO> listNotice(String currentUserId) {
        // 个人消息 + 全员公告（targetUserId 为空串表示全员），按时间倒序
        List<InfoNoticePO> rows = noticeMapper.selectList(
            new LambdaQueryWrapper<InfoNoticePO>()
                .and(w -> w.eq(InfoNoticePO::getTargetUserId, StrUtil.blankToDefault(currentUserId, ""))
                    .or().eq(InfoNoticePO::getTargetUserId, ""))
                .orderByDesc(InfoNoticePO::getCreateTime)
                .last("LIMIT 50"));
        if (rows.isEmpty()) {
            return Collections.emptyList();
        }
        // 全员公告一行服务多人，已读状态只能来自按人存放的明细表
        List<Long> broadcastIds = rows.stream()
            .filter(r -> StrUtil.isEmpty(r.getTargetUserId()))
            .map(InfoNoticePO::getId)
            .collect(Collectors.toList());
        Map<Long, LocalDateTime> readTimeByNotice = findMyBroadcastReads(broadcastIds, currentUserId);
        return rows.stream().map(r -> toNoticeVO(r, readTimeByNotice)).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markNoticeRead(Long noticeId, String targetUserId) {
        InfoNoticePO notice = noticeMapper.selectById(noticeId);
        if (notice == null) {
            return;
        }
        if (StrUtil.isBlank(notice.getTargetUserId())) {
            // 全员公告：一人一条明细，本行 is_read 不能被任何人的点击改动
            checkUser(targetUserId);
            Long exists = noticeReadMapper.selectCount(
                new LambdaQueryWrapper<InfoNoticeReadPO>()
                    .eq(InfoNoticeReadPO::getNoticeId, noticeId)
                    .eq(InfoNoticeReadPO::getUserId, targetUserId));
            if (exists != null && exists > 0) {
                return;
            }
            InfoNoticeReadPO read = new InfoNoticeReadPO();
            read.setId(IdUtil.getSnowflakeNextId());
            read.setNoticeId(noticeId);
            read.setUserId(targetUserId);
            read.setReadTime(LocalDateTime.now());
            noticeReadMapper.insert(read);
            return;
        }
        // 仅本人可标记自己的消息已读
        if (!notice.getTargetUserId().equals(targetUserId)) {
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
    public Map<String, Object> noticePage(String keyword, String type, String scope,
                                         int pageNo, int pageSize) {
        int size = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        int page = Math.max(pageNo, 1);
        Map<String, Object> params = new HashMap<>(8);
        params.put("keyword", StrUtil.trimToNull(keyword));
        params.put("type", StrUtil.trimToNull(type));
        params.put("scope", StrUtil.trimToNull(scope));
        params.put("offset", (page - 1) * size);
        params.put("limit", size);

        long total = noticeMapper.selectNoticePageCount(params);
        List<InfoNoticeVO> list = total == 0
            ? Collections.emptyList()
            : noticeMapper.selectNoticePage(params).stream().map(this::toNoticeRowVO).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", page);
        result.put("pageSize", size);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeNotice(Long noticeId) {
        // @TableLogic 逻辑删除；已读明细留着，它是撤回前的事实记录，且列表与未读数都按公告行过滤
        noticeMapper.deleteById(noticeId);
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadNoticeCount(String targetUserId) {
        // 个人消息：一人一行，本行 is_read 就是该人的状态
        long personal = StrUtil.isBlank(targetUserId) ? 0 : noticeMapper.selectCount(
            new LambdaQueryWrapper<InfoNoticePO>()
                .eq(InfoNoticePO::getTargetUserId, targetUserId)
                .eq(InfoNoticePO::getIsRead, "0"));
        // 全员公告：逐人判断有没有已读明细，不能数公告行数
        long broadcast = noticeMapper.selectBroadcastUnreadCount(StrUtil.blankToDefault(targetUserId, ""));
        return personal + broadcast;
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

    /** 当前用户对这批全员公告的已读明细：noticeId -> 已读时间（未读的不出现在 map 里） */
    private Map<Long, LocalDateTime> findMyBroadcastReads(List<Long> broadcastIds, String userId) {
        if (broadcastIds.isEmpty() || StrUtil.isBlank(userId)) {
            return Collections.emptyMap();
        }
        Map<Long, LocalDateTime> readTimeByNotice = new HashMap<>(broadcastIds.size());
        for (InfoNoticeReadPO read : noticeReadMapper.selectList(
            new LambdaQueryWrapper<InfoNoticeReadPO>()
                .in(InfoNoticeReadPO::getNoticeId, broadcastIds)
                .eq(InfoNoticeReadPO::getUserId, userId))) {
            readTimeByNotice.put(read.getNoticeId(), read.getReadTime());
        }
        return readTimeByNotice;
    }

    /**
     * 公告 PO -> 当前用户视角的 VO
     * <p>
     * 全员公告（targetUserId 空）的已读状态来自明细表；个人消息一行就是一个收件人，
     * 本行 is_read 即其真实状态。
     */
    private InfoNoticeVO toNoticeVO(InfoNoticePO po, Map<Long, LocalDateTime> readTimeByNotice) {
        InfoNoticeVO vo = new InfoNoticeVO();
        vo.setId(String.valueOf(po.getId()));
        vo.setType(po.getType());
        vo.setTitle(po.getTitle());
        vo.setContent(po.getContent());
        vo.setSourceType(po.getSourceType());
        vo.setSourceId(po.getSourceId());
        vo.setSourceUserId(po.getSourceUserId());
        vo.setSourceUserName(po.getSourceUserName());
        vo.setTargetUserId(StrUtil.blankToDefault(po.getTargetUserId(), ""));
        vo.setUrl(po.getUrl());
        vo.setCreateTime(formatTime(po.getCreateTime()));
        if (StrUtil.isBlank(po.getTargetUserId())) {
            boolean read = readTimeByNotice.containsKey(po.getId());
            vo.setIsRead(read ? "1" : "0");
            vo.setReadTime(read ? formatTime(readTimeByNotice.get(po.getId())) : null);
        } else {
            vo.setIsRead("1".equals(po.getIsRead()) ? "1" : "0");
            vo.setReadTime(formatTime(po.getReadTime()));
        }
        return vo;
    }

    /** 管理端行数据(Map，键为列名下划线命名) -> VO；全员公告给已读人数，个人消息给接收人姓名 */
    private InfoNoticeVO toNoticeRowVO(Map<String, Object> row) {
        InfoNoticeVO vo = new InfoNoticeVO();
        String targetUserId = str(row.get("target_user_id"));
        boolean broadcast = StrUtil.isEmpty(targetUserId);
        vo.setId(str(row.get("id")));
        vo.setType(str(row.get("type")));
        vo.setTitle(str(row.get("title")));
        vo.setContent(str(row.get("content")));
        vo.setSourceType(str(row.get("source_type")));
        vo.setSourceId(str(row.get("source_id")));
        vo.setSourceUserId(str(row.get("source_user_id")));
        vo.setSourceUserName(str(row.get("source_user_name")));
        vo.setTargetUserId(targetUserId);
        vo.setTargetUserName(str(row.get("target_user_name")));
        vo.setUrl(str(row.get("url")));
        vo.setCreateTime(formatDisplayTime(row.get("create_time")));
        if (broadcast) {
            // 一行服务多人，本行 is_read 表达不了任何人，管理端只看已读人数
            vo.setReadCount(toInt(row.get("read_count")));
        } else {
            vo.setIsRead("1".equals(str(row.get("is_read"))) ? "1" : "0");
            vo.setReadTime(formatDisplayTime(row.get("read_time")));
        }
        return vo;
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }

    /**
     * varchar 的 article_id 安全转 Long：空白与历史脏值返回 null，由调用方跳过这条收藏。
     * <p>info_article_collection.article_id 是 varchar，直接 Long.valueOf 会让一条脏数据
     * 把整个「我的收藏」列表打成 500。</p>
     */
    private static Long toLongId(String rawId) {
        if (StrUtil.isBlank(rawId)) {
            return null;
        }
        try {
            return Long.valueOf(rawId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer toInt(Object value) {
        return value == null ? 0 : Integer.valueOf(value.toString());
    }

    private static String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(DISPLAY_TIME);
    }

    /** JDBC 时间值 -> 展示字符串（PG 驱动对 timestamp 返回 java.sql.Timestamp） */
    private static String formatDisplayTime(Object value) {
        LocalDateTime time = toLocalDateTime(value);
        return time == null ? null : time.format(DISPLAY_TIME);
    }

    private static LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime time) {
            return time;
        }
        return value instanceof java.sql.Timestamp ts ? ts.toLocalDateTime() : null;
    }
}