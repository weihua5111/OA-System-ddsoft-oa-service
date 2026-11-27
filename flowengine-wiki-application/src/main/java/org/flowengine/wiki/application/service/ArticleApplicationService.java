package org.flowengine.wiki.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.wiki.application.dto.ArticleDetailVO;
import org.flowengine.wiki.application.dto.ArticleQuery;
import org.flowengine.wiki.application.dto.ArticleSaveCmd;
import org.flowengine.wiki.application.dto.ArticleVO;
import org.flowengine.wiki.application.dto.VersionVO;
import org.flowengine.wiki.application.support.ArticleAssembler;
import org.flowengine.wiki.application.support.WikiIdText;
import org.flowengine.wiki.application.support.WikiText;
import org.flowengine.wiki.domain.common.PageResult;
import org.flowengine.wiki.domain.entity.WikiArticle;
import org.flowengine.wiki.domain.entity.WikiCategory;
import org.flowengine.wiki.domain.entity.WikiFavorite;
import org.flowengine.wiki.domain.entity.WikiLike;
import org.flowengine.wiki.domain.entity.WikiVersion;
import org.flowengine.wiki.domain.enums.WikiArticleStatus;
import org.flowengine.wiki.domain.repository.ArticleRepository;
import org.flowengine.wiki.domain.repository.CategoryRepository;
import org.flowengine.wiki.domain.repository.FavoriteRepository;
import org.flowengine.wiki.domain.repository.LikeRepository;
import org.flowengine.wiki.domain.repository.VersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 文档应用服务（企业百科核心）。
 * 20261127-chenweihua：只注入仓储端口 + 空间/目录服务 + 组装器，不出现 Mapper；
 * 事务注解只放 public 写方法；所有入参手写 if + ServiceException。
 *
 * <p>三条不可违背的业务口径：
 * 1. 正文写库前必须过 {@link WikiText#sanitize}，纯文本同步写入 content_text 供检索；
 * 2. 版本号只在「已发布文档被改动」时 +1，并落一条快照——草稿反复改不污染版本历史；
 * 3. 计数（阅读/点赞/收藏）一律原子自增，点赞收藏先落关系表，插入成功才 +1。
 */
@Service
@RequiredArgsConstructor
public class ArticleApplicationService {

    private final ArticleRepository articleRepository;
    private final CategoryRepository categoryRepository;
    private final VersionRepository versionRepository;
    private final FavoriteRepository favoriteRepository;
    private final LikeRepository likeRepository;
    private final SpaceApplicationService spaceApplicationService;
    private final CategoryApplicationService categoryApplicationService;
    private final ArticleAssembler assembler;

    private static final int TITLE_MAX = 200;
    private static final int SUMMARY_MAX = 500;
    private static final int CONTENT_MAX = 100000;
    private static final int TAGS_MAX = 5;
    private static final int TAG_NAME_MAX = 20;
    private static final int CHANGE_NOTE_MAX = 200;
    private static final int KEYWORD_MAX = 50;
    private static final int PAGE_SIZE_MAX = 100;
    private static final int VERSION_LIST_MAX = 100;
    private static final String NOT_DELETED = "0";
    private static final String FLAG_YES = "1";
    private static final String FLAG_NO = "0";
    private static final String ORDER_HOT = "hot";

    // ==================== 查询 ====================

    /**
     * 文档分页。
     * mine=true 时按当前用户过滤且不限制状态（含草稿/归档）；否则只出已发布。
     * 目录筛选会展开子孙目录——点一级目录能看到整棵子树下的文档。
     */
    public PageResult<ArticleVO> page(ArticleQuery query, Long viewerId, boolean isAdmin) {
        ArticleQuery q = query == null ? new ArticleQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = normalizePageSize(q.getPageSize());
        boolean mine = Boolean.TRUE.equals(q.getMine());
        Long spaceId = WikiIdText.parse(q.getSpaceId(), "空间ID");
        Long categoryId = WikiIdText.parse(q.getCategoryId(), "目录ID");
        String keyword = validateKeyword(q.getKeyword());
        String status = validateStatusFilter(q.getStatus(), mine, isAdmin);
        List<Long> categoryIds = expandCategoryIds(spaceId, categoryId);
        PageResult<WikiArticle> p = articleRepository.page(spaceId, categoryIds,
                mine ? viewerId : null, keyword, status, status == null && !mine,
                ORDER_HOT.equals(q.getOrder()) ? ORDER_HOT : "latest", pageNum, pageSize);
        return PageResult.of(assembler.toVOList(p.getRows(), viewerId, isAdmin),
                p.getTotal(), pageNum, pageSize);
    }

    /** 详情：先鉴权再自增阅读数；回显 +1 避免与列表观感不一致 */
    public ArticleDetailVO detail(Long id, Long viewerId, boolean isAdmin) {
        return detail(id, viewerId, isAdmin, true);
    }

    /**
     * 详情（可关闭阅读计数）。
     * 20261127-chenweihua：编辑页需要拿原始 HTML 回填，若也计阅读，
     * 作者每次编辑都会把自己的文档多刷一次阅读量；故编辑入口传 countRead=false。
     */
    public ArticleDetailVO detail(Long id, Long viewerId, boolean isAdmin, boolean countRead) {
        WikiArticle article = requireArticle(id);
        article.assertReadableBy(viewerId, isAdmin);
        // 只有已发布文档才计阅读：作者反复预览草稿不应把阅读数刷高
        int baseRead = article.getReadCount() == null ? 0 : article.getReadCount();
        if (countRead && article.published()) {
            articleRepository.incrReadCount(id);
            baseRead += 1;
        }
        ArticleDetailVO vo = assembler.toDetail(article, viewerId, isAdmin);
        vo.setReadCount(baseRead);
        return vo;
    }

    /** 我的文档（含草稿/归档） */
    public PageResult<ArticleVO> mine(Long userId, int pageNum, int pageSize) {
        int pn = Math.max(1, pageNum);
        int ps = normalizePageSize(pageSize);
        PageResult<WikiArticle> p = articleRepository.page(null, null, userId, null, null, false,
                "latest", pn, ps);
        return PageResult.of(assembler.toVOList(p.getRows(), userId, false), p.getTotal(), pn, ps);
    }

    /** 我的收藏：先分页取关系，再批量回查文档并按收藏顺序排列 */
    public PageResult<ArticleVO> myFavorites(Long userId, int pageNum, int pageSize) {
        int pn = Math.max(1, pageNum);
        int ps = normalizePageSize(pageSize);
        PageResult<WikiFavorite> p = favoriteRepository.pageByUser(userId, pn, ps);
        if (p.getRows().isEmpty()) {
            return PageResult.empty(pn, ps);
        }
        List<Long> ids = p.getRows().stream().map(WikiFavorite::getArticleId).toList();
        Map<Long, WikiArticle> byId = articleRepository.selectByIds(ids).stream()
                .collect(Collectors.toMap(WikiArticle::getId, Function.identity()));
        // 只保留当前用户仍可读的：他人已下架/归档/删除的文档不能靠收藏夹绕过可见性
        List<WikiArticle> ordered = ids.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .filter(article -> article.published() || userId.equals(article.getAuthorId()))
                .toList();
        return PageResult.of(assembler.toVOList(ordered, userId, false), p.getTotal(), pn, ps);
    }

    /** 版本列表（仅作者/管理员可看；只下发元信息，不含正文） */
    public List<VersionVO> versions(Long id, Long viewerId, boolean isAdmin) {
        WikiArticle article = requireArticle(id);
        article.assertReadableBy(viewerId, isAdmin);
        List<WikiVersion> versions = versionRepository.selectByArticleId(id);
        if (versions.size() > VERSION_LIST_MAX) {
            versions = versions.subList(0, VERSION_LIST_MAX);
        }
        Map<Long, String> editorNames = assembler.userNames(
                versions.stream().map(WikiVersion::getEditorId).filter(Objects::nonNull).distinct().toList());
        List<VersionVO> vos = new ArrayList<>(versions.size());
        for (WikiVersion v : versions) {
            VersionVO vo = new VersionVO();
            vo.setVersionNo(v.getVersionNo());
            vo.setTitle(v.getTitle());
            vo.setSummary(v.getSummary());
            vo.setChangeNote(v.getChangeNote());
            vo.setEditorId(ArticleAssembler.idStr(v.getEditorId()));
            vo.setEditorName(editorNames.get(v.getEditorId()));
            vo.setCreateTime(ArticleAssembler.formatTime(v.getCreateTime()));
            vos.add(vo);
        }
        return vos;
    }

    // ==================== 写入 ====================

    /** 新建文档：默认草稿（作者在编辑页显式点「发布」才对外可见） */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ArticleSaveCmd cmd, Long userId) {
        if (cmd == null) {
            throw new ServiceException("文档内容不能为空");
        }
        Long spaceId = WikiIdText.require(cmd.getSpaceId(), "空间ID");
        spaceApplicationService.requireEnabled(spaceId);
        Long categoryId = WikiIdText.require(cmd.getCategoryId(), "目录ID");
        categoryApplicationService.requireInSpace(categoryId, spaceId);

        String title = validateTitle(cmd.getTitle());
        String content = WikiText.sanitize(cmd.getContent());
        String contentText = validateContent(content);
        String summary = summaryOrAuto(cmd.getSummary(), contentText);
        String tags = tagsToJson(cmd.getTags());

        LocalDateTime now = LocalDateTime.now();
        WikiArticle article = new WikiArticle();
        article.setSpaceId(spaceId);
        article.setCategoryId(categoryId);
        article.setTitle(title);
        article.setSummary(summary);
        article.setContent(content);
        article.setContentText(contentText);
        article.setTags(tags);
        article.setStatus(WikiArticleStatus.DRAFT.getCode());
        article.setTopFlag(FLAG_NO);
        article.setEssenceFlag(FLAG_NO);
        article.setVersion(1);
        article.setReadCount(0);
        article.setLikeCount(0);
        article.setFavoriteCount(0);
        article.setAuthorId(userId);
        article.setDelFlag(NOT_DELETED);
        article.setCreateBy(userId);
        article.setCreateTime(now);
        articleRepository.insert(article);
        return article.getId();
    }

    /**
     * 编辑文档：作者或管理员。
     * 已发布文档改动会 +1 版本并落快照；草稿改动不留快照（草稿历史无审计价值）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ArticleSaveCmd cmd, Long userId, boolean isAdmin) {
        if (cmd == null) {
            throw new ServiceException("文档内容不能为空");
        }
        WikiArticle article = requireArticle(id);
        article.assertEditableBy(userId, isAdmin);
        if (article.archived()) {
            throw new ServiceException("文档已归档，请先恢复发布后再编辑");
        }
        Long categoryId = WikiIdText.require(cmd.getCategoryId(), "目录ID");
        categoryApplicationService.requireInSpace(categoryId, article.getSpaceId());

        String content = WikiText.sanitize(cmd.getContent());
        String contentText = validateContent(content);
        article.setCategoryId(categoryId);
        article.setTitle(validateTitle(cmd.getTitle()));
        article.setSummary(summaryOrAuto(cmd.getSummary(), contentText));
        article.setContent(content);
        article.setContentText(contentText);
        article.setTags(tagsToJson(cmd.getTags()));
        article.setUpdateBy(userId);
        if (article.published()) {
            article.setVersion(nextVersion(article));
        }
        articleRepository.updateContent(article);
        if (article.published()) {
            snapshot(article, userId, changeNoteOrDefault(cmd.getChangeNote(), "编辑发布"));
        }
    }

    /** 发布：草稿/归档 → 已发布；首次发布落 v1 快照，重复发布幂等报错 */
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id, Long userId, boolean isAdmin) {
        WikiArticle article = requireArticle(id);
        article.assertEditableBy(userId, isAdmin);
        if (article.published()) {
            throw new ServiceException("文档已发布");
        }
        article.publish(LocalDateTime.now());
        article.setUpdateBy(userId);
        articleRepository.updateStatus(article);
        if (versionRepository.selectByNo(id, article.getVersion()) == null) {
            snapshot(article, userId, "发布");
        }
    }

    /** 归档：仅管理员（控制器 by wiki:admin:edit），归档后只读 */
    @Transactional(rollbackFor = Exception.class)
    public void archive(Long id, Long userId) {
        WikiArticle article = requireArticle(id);
        article.archive();
        article.setUpdateBy(userId);
        articleRepository.updateStatus(article);
    }

    /** 删除：软删文档并清理赞/藏关系（版本保留，用于事后追溯） */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long userId, boolean isAdmin) {
        WikiArticle article = requireArticle(id);
        article.assertEditableBy(userId, isAdmin);
        if (articleRepository.softDeleteById(id) == 0) {
            return;
        }
        favoriteRepository.softDeleteByArticleId(id);
        likeRepository.softDeleteByArticleId(id);
    }

    /** 回滚到指定版本：以该版本内容生成一个新版本（不删除既有历史） */
    @Transactional(rollbackFor = Exception.class)
    public void rollback(Long id, Integer versionNo, Long userId, boolean isAdmin) {
        WikiArticle article = requireArticle(id);
        article.assertEditableBy(userId, isAdmin);
        if (article.archived()) {
            throw new ServiceException("文档已归档，请先恢复发布后再回滚");
        }
        WikiVersion target = versionRepository.selectByNo(id, versionNo);
        if (target == null) {
            throw new ServiceException("版本不存在");
        }
        String content = WikiText.sanitize(target.getContent());
        String contentText = WikiText.stripHtml(content);
        article.setTitle(target.getTitle());
        article.setSummary(StringUtils.hasText(target.getSummary())
                ? target.getSummary() : WikiText.autoSummary(contentText));
        article.setContent(content);
        article.setContentText(contentText);
        article.setUpdateBy(userId);
        if (article.published()) {
            article.setVersion(nextVersion(article));
        }
        articleRepository.updateContent(article);
        if (article.published()) {
            snapshot(article, userId, "回滚到 v" + versionNo);
        }
    }

    /** 置顶/取消置顶（管理员） */
    @Transactional(rollbackFor = Exception.class)
    public void markTop(Long id, boolean top) {
        requireArticle(id);
        articleRepository.markTop(id, top ? FLAG_YES : FLAG_NO);
    }

    /** 精华/取消精华（管理员） */
    @Transactional(rollbackFor = Exception.class)
    public void markEssence(Long id, boolean essence) {
        requireArticle(id);
        articleRepository.markEssence(id, essence ? FLAG_YES : FLAG_NO);
    }

    // ==================== 互动（幂等，不计分） ====================

    /** 点赞：ON CONFLICT 幂等，插入成功才 +1 */
    @Transactional(rollbackFor = Exception.class)
    public void like(Long id, Long userId) {
        WikiArticle article = requireArticle(id);
        article.assertReadableBy(userId, false);
        WikiLike like = new WikiLike();
        like.setUserId(userId);
        like.setArticleId(id);
        like.setDelFlag(NOT_DELETED);
        like.setCreateBy(userId);
        like.setCreateTime(LocalDateTime.now());
        if (likeRepository.insertIfAbsent(like)) {
            articleRepository.incrLikeCount(id, 1);
        }
    }

    /** 取消点赞：影响 0 行说明本就未赞，直接返回不扣计数 */
    @Transactional(rollbackFor = Exception.class)
    public void unlike(Long id, Long userId) {
        requireArticle(id);
        if (likeRepository.softDelete(userId, id) == 0) {
            return;
        }
        articleRepository.incrLikeCount(id, -1);
    }

    /** 收藏：ON CONFLICT 幂等，插入成功才 +1 */
    @Transactional(rollbackFor = Exception.class)
    public void favorite(Long id, Long userId) {
        WikiArticle article = requireArticle(id);
        article.assertReadableBy(userId, false);
        WikiFavorite favorite = new WikiFavorite();
        favorite.setUserId(userId);
        favorite.setArticleId(id);
        favorite.setDelFlag(NOT_DELETED);
        favorite.setCreateBy(userId);
        favorite.setCreateTime(LocalDateTime.now());
        if (favoriteRepository.insertIfAbsent(favorite)) {
            articleRepository.incrFavoriteCount(id, 1);
        }
    }

    /** 取消收藏：影响 0 行说明本就未收藏 */
    @Transactional(rollbackFor = Exception.class)
    public void unfavorite(Long id, Long userId) {
        requireArticle(id);
        if (favoriteRepository.softDelete(userId, id) == 0) {
            return;
        }
        articleRepository.incrFavoriteCount(id, -1);
    }

    // ==================== 私有工具 ====================

    private WikiArticle requireArticle(Long id) {
        if (id == null) {
            throw new ServiceException("文档ID不能为空");
        }
        WikiArticle article = articleRepository.selectById(id);
        if (article == null) {
            throw new ServiceException("文档不存在或已删除");
        }
        return article;
    }

    /**
     * 目录筛选展开：点击一级目录要能看到整棵子树下的文档。
     * 空间未知时退化为「只看该目录」（没有全量目录可遍历）。
     */
    private List<Long> expandCategoryIds(Long spaceId, Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        if (spaceId == null) {
            return List.of(categoryId);
        }
        List<WikiCategory> all = categoryRepository.selectBySpaceId(spaceId);
        Map<Long, List<Long>> childrenOf = new HashMap<>();
        for (WikiCategory c : all) {
            childrenOf.computeIfAbsent(c.getParentId(), k -> new ArrayList<>()).add(c.getId());
        }
        Set<Long> ids = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(categoryId);
        while (!queue.isEmpty()) {
            Long cursor = queue.poll();
            if (!ids.add(cursor)) {
                continue;
            }
            List<Long> children = childrenOf.get(cursor);
            if (children != null) {
                queue.addAll(children);
            }
        }
        return new ArrayList<>(ids);
    }

    private void snapshot(WikiArticle article, Long editorId, String changeNote) {
        WikiVersion version = new WikiVersion();
        version.setArticleId(article.getId());
        version.setVersionNo(article.getVersion());
        version.setTitle(article.getTitle());
        version.setSummary(article.getSummary());
        version.setContent(article.getContent());
        version.setChangeNote(changeNote);
        version.setEditorId(editorId);
        version.setDelFlag(NOT_DELETED);
        version.setCreateBy(editorId);
        version.setCreateTime(LocalDateTime.now());
        versionRepository.insert(version);
    }

    private static int nextVersion(WikiArticle article) {
        return (article.getVersion() == null ? 1 : article.getVersion()) + 1;
    }

    private static String validateTitle(String title) {
        if (!StringUtils.hasText(title)) {
            throw new ServiceException("文档标题不能为空");
        }
        String trimmed = title.trim();
        if (trimmed.length() > TITLE_MAX) {
            throw new ServiceException("文档标题不能超过" + TITLE_MAX + "字");
        }
        return trimmed;
    }

    /** 正文校验：原样长度上限 → 抽纯文本非空；返回检索用纯文本 */
    private static String validateContent(String html) {
        if (html != null && html.length() > CONTENT_MAX) {
            throw new ServiceException("文档正文不能超过" + CONTENT_MAX + "字");
        }
        String contentText = WikiText.stripHtml(html);
        if (!StringUtils.hasText(contentText)) {
            throw new ServiceException("文档正文不能为空");
        }
        return contentText;
    }

    private static String summaryOrAuto(String summary, String contentText) {
        if (!StringUtils.hasText(summary)) {
            return WikiText.autoSummary(contentText);
        }
        String trimmed = summary.trim();
        if (trimmed.length() > SUMMARY_MAX) {
            throw new ServiceException("摘要不能超过" + SUMMARY_MAX + "字");
        }
        return trimmed;
    }

    /** 标签规范化：trim/去空/去重（保序），≤5 个、每个≤20 字；落库为 JSON 数组串 */
    private static String tagsToJson(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return "[]";
        }
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String item : raw) {
            if (item == null) {
                continue;
            }
            String name = item.trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > TAG_NAME_MAX) {
                throw new ServiceException("单个标签不能超过" + TAG_NAME_MAX + "字");
            }
            names.add(name);
        }
        if (names.size() > TAGS_MAX) {
            throw new ServiceException("标签最多" + TAGS_MAX + "个");
        }
        return JsonUtils.toJsonString(new ArrayList<>(names));
    }

    private static String changeNoteOrDefault(String changeNote, String fallback) {
        if (!StringUtils.hasText(changeNote)) {
            return fallback;
        }
        String trimmed = changeNote.trim();
        if (trimmed.length() > CHANGE_NOTE_MAX) {
            throw new ServiceException("变更说明不能超过" + CHANGE_NOTE_MAX + "字");
        }
        return trimmed;
    }

    /**
     * 状态过滤校验。
     * 20261128-chenweihua：留空走默认口径（前台只出已发布）；查非 published 状态
     * 必须是「自己的文档」或持有治理权限，否则可用 status=archived 绕过可见性。
     */
    private static String validateStatusFilter(String status, boolean mine, boolean isAdmin) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        String normalized = status.trim();
        boolean valid = WikiArticleStatus.DRAFT.getCode().equals(normalized)
                || WikiArticleStatus.PUBLISHED.getCode().equals(normalized)
                || WikiArticleStatus.ARCHIVED.getCode().equals(normalized);
        if (!valid) {
            throw new ServiceException("文档状态参数不正确");
        }
        if (!mine && !isAdmin && !WikiArticleStatus.PUBLISHED.getCode().equals(normalized)) {
            throw new ServiceException("无权查看该状态的文档");
        }
        return normalized;
    }

    private static String validateKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.length() > KEYWORD_MAX) {
            throw new ServiceException("搜索关键词不能超过" + KEYWORD_MAX + "字");
        }
        return trimmed;
    }

    private static int normalizePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return 10;
        }
        return Math.min(pageSize, PAGE_SIZE_MAX);
    }
}
