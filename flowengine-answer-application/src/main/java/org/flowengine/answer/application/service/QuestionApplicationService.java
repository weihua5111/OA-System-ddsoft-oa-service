package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.application.dto.QuestionBriefVO;
import org.flowengine.answer.application.dto.QuestionDetailVO;
import org.flowengine.answer.application.dto.QuestionPublishCmd;
import org.flowengine.answer.application.dto.QuestionQuery;
import org.flowengine.answer.application.dto.QuestionUpdateCmd;
import org.flowengine.answer.application.dto.QuestionVO;
import org.flowengine.answer.application.support.AnswerAssembler;
import org.flowengine.answer.application.support.HtmlSanitizer;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.entity.QaCollect;
import org.flowengine.answer.domain.entity.QaLike;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.enums.BountyStatus;
import org.flowengine.answer.domain.enums.QuestionStatus;
import org.flowengine.answer.domain.enums.TargetType;
import org.flowengine.answer.domain.repository.AnswerRepository;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.domain.repository.CollectRepository;
import org.flowengine.answer.domain.repository.CommentRepository;
import org.flowengine.answer.domain.repository.InviteRepository;
import org.flowengine.answer.domain.repository.LikeRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.answer.domain.repository.QuestionTagRepository;
import org.flowengine.answer.domain.repository.TagRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.community.application.community.dto.PointsAccountVO;
import org.flowengine.community.application.community.service.PointsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 提问应用服务（Task 6，设计书 §4.2/§4.4）。
 * 20261126-chenweihua：只注入 Repository 端口 + PointsService/UserService/AnswerAssembler，
 * 不出现任何 *Mapper（ArchUnit R4）；事务注解只放本层 public 写方法；入参手写 if + ServiceException。
 *
 * <p>积分口径：发布提问 +2（QA_ASK）；悬赏设置即冻结（freezeReward 余额不足抛
 * IllegalStateException，本层捕获包装为 ServiceException，禁裸抛底层异常）；点赞/收藏不计分。
 * 关闭带 active 悬赏走 refundIfActive 幂等守卫（=1 才退还），防并发重复退还。
 *
 * <p>publish 余额预检裁决：先 getAccount 预检可用积分，不足直接拒绝、问题不落库
 * （测试口径 verify insert never）；insert 回填雪花 id 后再 freezeReward——冻结仍是原子终守卫，
 * 预检与冻结之间的竞态由冻结失败包装兜底，事务回滚保证不残留半截数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionApplicationService {

    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final CommentRepository commentRepository;
    private final QuestionTagRepository questionTagRepository;
    private final TagRepository tagRepository;
    private final LikeRepository likeRepository;
    private final CollectRepository collectRepository;
    private final InviteRepository inviteRepository;
    private final CategoryRepository categoryRepository;
    private final PointsService pointsService;
    private final AnswerAssembler assembler;

    /** 标题上限（设计书 §4 提问校验） */
    private static final int TITLE_MAX = 200;
    /** 正文原样上限：content 为 text 列不设库约束，应用层挡超长 HTML 防存储/渲染放大 */
    private static final int CONTENT_MAX = 50000;
    /** 标签个数上限 */
    private static final int TAGS_MAX = 5;
    /** 单个标签字数上限 */
    private static final int TAG_NAME_MAX = 20;
    /** 分页上限（设计书 §4.2 分页一律带上限） */
    private static final int PAGE_SIZE_MAX = 100;
    /** 发布提问行为积分（§4.4） */
    private static final int QA_ASK_POINTS = 2;
    /** 分类启用状态 char(1)：0 启用 / 1 停用 */
    private static final String CATEGORY_ENABLED = "0";
    private static final String NOT_DELETED = "0";

    // ==================== 发布 ====================

    /**
     * 发布提问：校验→落库拿雪花 id→可选悬赏冻结→标签找或建→QA_ASK +2→返回 id。
     * 全程同事务，任一步失败整体回滚（含已冻结积分）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publish(QuestionPublishCmd cmd, Long userId, String userName) {
        if (cmd == null) {
            throw new ServiceException("提问信息不能为空");
        }
        String title = validateTitle(cmd.getTitle());
        String content = HtmlSanitizer.sanitize(cmd.getContent());
        String contentText = validateContent(content);
        requireEnabledCategory(cmd.getCategoryId());
        List<String> tags = normalizeTags(cmd.getTags());

        Integer bountyPoints = cmd.getBountyPoints();
        if (bountyPoints != null && bountyPoints <= 0) {
            throw new ServiceException("悬赏积分必须大于0");
        }
        boolean hasBounty = bountyPoints != null;
        if (hasBounty) {
            if (cmd.getBountyDeadline() == null) {
                throw new ServiceException("悬赏截止时间不能为空");
            }
            if (!cmd.getBountyDeadline().isAfter(LocalDateTime.now())) {
                throw new ServiceException("悬赏截止时间必须晚于当前时间");
            }
            // 余额预检：不足直接拒绝，问题不落库（freezeReward 仍是落库后的原子终守卫）
            PointsAccountVO account = pointsService.getAccount(userId);
            int available = account == null || account.getAvailablePoints() == null
                    ? 0 : account.getAvailablePoints();
            if (available < bountyPoints) {
                throw new ServiceException("积分不足，无法悬赏");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        QaQuestion q = new QaQuestion();
        q.setTitle(title);
        q.setContent(content);
        q.setContentText(contentText);
        q.setCategoryId(cmd.getCategoryId());
        q.setAuthorId(userId);
        q.setStatus(QuestionStatus.OPEN.getCode());
        q.setViewCount(0);
        q.setAnswerCount(0);
        q.setLikeCount(0);
        q.setCollectCount(0);
        q.setBountyStatus(BountyStatus.NONE.getCode());
        q.setIsTop("0");
        q.setAttachments(cmd.getAttachments() == null || cmd.getAttachments().isEmpty()
                ? null : JsonUtils.toJsonString(cmd.getAttachments()));
        q.setDelFlag(NOT_DELETED);
        q.setCreateBy(userId);
        q.setCreateTime(now);
        // BaseMapper.insert 由 @TableId(ASSIGN_ID) 生成雪花 id 回填 PO 再转实体——先落库拿 id
        questionRepository.insert(q);
        Long qid = q.getId();

        if (hasBounty) {
            q.startBounty(bountyPoints, cmd.getBountyDeadline());
            try {
                pointsService.freezeReward(userId, qid, bountyPoints, userName);
            } catch (IllegalStateException e) {
                // 裁决：禁裸抛底层异常——预检通过后被并发消费掉的竞态在此兜底
                throw new ServiceException("积分不足，无法悬赏");
            }
            questionRepository.updateBounty(q);
        }

        if (!tags.isEmpty()) {
            List<Long> tagIds = resolveTagIds(tags, userId);
            questionTagRepository.insertBatch(qid, tagIds);
            for (Long tagId : tagIds) {
                tagRepository.incrUseCount(tagId, 1);
            }
        }

        pointsService.grantReward(userId, userName, "QA_ASK", qid, QA_ASK_POINTS, "发布提问");
        return qid;
    }

    // ==================== 查询 ====================

    /** 广场分页：tab/categoryId/tagId/keyword/status 透传仓储，批量组装 VO（禁 N+1） */
    public PageResult<QuestionVO> page(QuestionQuery query, Long viewerId) {
        QuestionQuery q = query == null ? new QuestionQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = normalizePageSize(q.getPageSize());
        String tab = StringUtils.hasText(q.getTab()) ? q.getTab() : "latest";
        PageResult<QaQuestion> p = questionRepository.page(tab, q.getCategoryId(), q.getTagId(),
                q.getKeyword(), q.getStatus(), pageNum, pageSize);
        return PageResult.of(assembler.toVOList(p.getRows(), viewerId), p.getTotal(), pageNum, pageSize);
    }

    /** 详情：浏览数 +1（原子自增），附件 JSON 解析，当前用户赞/藏标记 */
    public QuestionDetailVO detail(Long id, Long viewerId) {
        QaQuestion q = requireQuestion(id);
        questionRepository.incrViewCount(id);
        QuestionDetailVO vo = assembler.toDetailVO(q, viewerId);
        // 本次浏览已计入，回显 +1 避免前端比列表少一次的观感差
        vo.setViewCount((q.getViewCount() == null ? 0 : q.getViewCount()) + 1);
        return vo;
    }

    /** 相似问题推荐（提问防重复）：仓储双字 gram ILIKE 重叠排序取前 5 */
    public List<QuestionBriefVO> similar(String title) {
        if (!StringUtils.hasText(title)) {
            return List.of();
        }
        return questionRepository.similarByTitle(title.trim(), 5).stream().map(q -> {
            QuestionBriefVO vo = new QuestionBriefVO();
            vo.setId(AnswerAssembler.idStr(q.getId()));
            vo.setTitle(q.getTitle());
            vo.setStatus(q.getStatus());
            vo.setAnswerCount(q.getAnswerCount() == null ? 0 : q.getAnswerCount());
            return vo;
        }).toList();
    }

    /** 我的提问分页 */
    public PageResult<QuestionVO> myQuestions(Long userId, int pageNum, int pageSize) {
        int pn = Math.max(1, pageNum);
        int ps = normalizePageSize(pageSize);
        PageResult<QaQuestion> p = questionRepository.pageByAuthor(userId, pn, ps);
        return PageResult.of(assembler.toVOList(p.getRows(), userId), p.getTotal(), pn, ps);
    }

    /** 我的收藏分页：收藏分页→批量回查问题→按收藏顺序组装（收藏时间倒序即仓储页序） */
    public PageResult<QuestionVO> myCollects(Long userId, int pageNum, int pageSize) {
        int pn = Math.max(1, pageNum);
        int ps = normalizePageSize(pageSize);
        PageResult<QaCollect> p = collectRepository.pageByUser(userId, pn, ps);
        if (p.getRows().isEmpty()) {
            return PageResult.empty(pn, ps);
        }
        List<Long> qids = p.getRows().stream().map(QaCollect::getQuestionId).toList();
        Map<Long, QaQuestion> byId = questionRepository.selectByIds(qids).stream()
                .collect(Collectors.toMap(QaQuestion::getId, Function.identity()));
        List<QaQuestion> ordered = qids.stream().map(byId::get).filter(Objects::nonNull).toList();
        return PageResult.of(assembler.toVOList(ordered, userId), p.getTotal(), pn, ps);
    }

    // ==================== 编辑 / 删除 / 关闭 ====================

    /**
     * 编辑问题：仅作者；updateContent 只 set 允许列；
     * 标签全量重建（softDeleteByQuestionId + insertBatch），useCount 只对差量增减。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, QuestionUpdateCmd cmd, Long userId) {
        if (cmd == null) {
            throw new ServiceException("编辑信息不能为空");
        }
        QaQuestion q = requireQuestion(id);
        q.assertEditableBy(userId, false);
        // closed 为终态只读：关闭后内容不可再改（与回答冻结口径一致）
        if (QuestionStatus.CLOSED.getCode().equals(q.getStatus())) {
            throw new ServiceException("问题已关闭，禁止编辑");
        }
        String title = validateTitle(cmd.getTitle());
        String content = HtmlSanitizer.sanitize(cmd.getContent());
        String contentText = validateContent(content);
        requireEnabledCategory(cmd.getCategoryId());

        q.setTitle(title);
        q.setContent(content);
        q.setContentText(contentText);
        q.setCategoryId(cmd.getCategoryId());
        q.setUpdateBy(userId);
        questionRepository.updateContent(q);

        if (cmd.getTags() != null) {
            List<String> names = normalizeTags(cmd.getTags());
            Set<Long> oldIds = new HashSet<>(questionTagRepository.selectTagIdsByQuestionId(id));
            List<Long> newIds = resolveTagIds(names, userId);
            questionTagRepository.softDeleteByQuestionId(id);
            if (!newIds.isEmpty()) {
                questionTagRepository.insertBatch(id, newIds);
            }
            Set<Long> newIdSet = new HashSet<>(newIds);
            for (Long oldId : oldIds) {
                if (!newIdSet.contains(oldId)) {
                    tagRepository.incrUseCount(oldId, -1);
                }
            }
            for (Long newId : newIdSet) {
                if (!oldIds.contains(newId)) {
                    tagRepository.incrUseCount(newId, 1);
                }
            }
        }
    }

    /**
     * 删除问题（软删）：作者或管理员；级联逐一对账（设计书 §4.2）——
     * question/answers/comments（softDeleteByQuestionId 已含回答的评论）/question_tag/likes（问题+回答）/collects/invites。
     *
     * <p>删除前必须结清 active 悬赏：到期任务是 del_flag='0' 范围扫描，软删后永远扫不到，
     * 冻结积分将无补偿地永久滞留。退还走 refundIfActive 幂等守卫（=1 才退），与关闭/到期同口径。
     * 标签 use_count 按删除前关联关系逐个回减，保持管理端使用次数与真实关联一致。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long userId, boolean isAdmin) {
        QaQuestion q = requireQuestion(id);
        q.assertEditableBy(userId, isAdmin);
        if (BountyStatus.ACTIVE.getCode().equals(q.getBountyStatus())
                && questionRepository.refundIfActive(id) == 1) {
            int points = q.getBountyPoints() == null ? 0 : q.getBountyPoints();
            if (!pointsService.refundReward(q.getAuthorId(), id, points, authorName(q.getAuthorId()))) {
                throw new ServiceException("退还冻结积分失败");
            }
        }
        // 回答 id 与标签 id 必须先取：软删后列表查询全部过滤，将无法定位关联行
        List<Long> answerIds = answerRepository.selectByQuestionId(id).stream().map(QaAnswer::getId).toList();
        List<Long> tagIds = questionTagRepository.selectTagIdsByQuestionId(id);
        // 条件软删影响 0 行 = 已被并发删除：短路，防重复回减标签 use_count
        if (questionRepository.softDeleteById(id) == 0) {
            return;
        }
        // 顺序不可调换：评论级联依赖 del_flag='0' 的回答 ids（CommentRepositoryImpl 先查回答再拼 OR），
        // 若先软删回答，同事务读己写会查回空 ids，回答下的评论全部残留。必须先删评论、后删回答。
        commentRepository.softDeleteByQuestionId(id);
        answerRepository.softDeleteByQuestionId(id);
        questionTagRepository.softDeleteByQuestionId(id);
        for (Long tagId : tagIds) {
            tagRepository.incrUseCount(tagId, -1);
        }
        likeRepository.softDeleteByTarget(TargetType.QUESTION.getCode(), id);
        likeRepository.softDeleteByTargets(TargetType.ANSWER.getCode(), answerIds);
        collectRepository.softDeleteByQuestionId(id);
        inviteRepository.softDeleteByQuestionId(id);
    }

    /**
     * 关闭问题：作者或管理员；closed 终态只读。
     * active 悬赏退还走 refundIfActive 幂等守卫（=1 才 refundReward），防与到期任务并发重复退还；
     * 关闭不再发通知（设计书 §4.6 无关闭事件）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long qid, Long userId, boolean isAdmin) {
        QaQuestion q = requireQuestion(qid);
        q.assertEditableBy(userId, isAdmin);
        q.close();
        // closeById 带 status<>closed 条件：重复/并发关闭影响 0 行，终态幂等，直接短路不做退还
        if (questionRepository.closeById(qid) == 0) {
            return;
        }
        if (BountyStatus.ACTIVE.getCode().equals(q.getBountyStatus())
                && questionRepository.refundIfActive(qid) == 1) {
            int points = q.getBountyPoints() == null ? 0 : q.getBountyPoints();
            // refundReward=false 表示 debitFromFrozen 影响 0 行（冻结已被并发消费）：
            // 与 refundOne 同口径抛异常回滚，防「状态已 refunded 而积分滞留」的无补偿窗口
            if (!pointsService.refundReward(q.getAuthorId(), qid, points, authorName(q.getAuthorId()))) {
                throw new ServiceException("退还冻结积分失败");
            }
        }
    }

    // ==================== 点赞 / 收藏（幂等，不计积分） ====================

    /** 点赞：ON CONFLICT DO NOTHING 单语句幂等；插入成功才 +1，并发重复点赞不产生计数漂移 */
    @Transactional(rollbackFor = Exception.class)
    public void like(Long qid, Long userId) {
        requireQuestion(qid);
        QaLike like = new QaLike();
        like.setUserId(userId);
        like.setTargetType(TargetType.QUESTION.getCode());
        like.setTargetId(qid);
        like.setDelFlag(NOT_DELETED);
        like.setCreateBy(userId);
        like.setCreateTime(LocalDateTime.now());
        if (likeRepository.insertIfAbsent(like)) {
            questionRepository.incrLikeCount(qid, 1);
        }
    }

    /** 取消点赞：条件更新影响 0 行即「未赞/已被并发取消」，直接返回不扣计数 */
    @Transactional(rollbackFor = Exception.class)
    public void unlike(Long qid, Long userId) {
        requireQuestion(qid);
        if (likeRepository.softDelete(userId, TargetType.QUESTION.getCode(), qid) == 0) {
            return;
        }
        questionRepository.incrLikeCount(qid, -1);
    }

    /** 收藏：ON CONFLICT DO NOTHING 单语句幂等；插入成功才 +1 */
    @Transactional(rollbackFor = Exception.class)
    public void collect(Long qid, Long userId) {
        requireQuestion(qid);
        QaCollect c = new QaCollect();
        c.setUserId(userId);
        c.setQuestionId(qid);
        c.setDelFlag(NOT_DELETED);
        c.setCreateBy(userId);
        c.setCreateTime(LocalDateTime.now());
        if (collectRepository.insertIfAbsent(c)) {
            questionRepository.incrCollectCount(qid, 1);
        }
    }

    /** 取消收藏：条件更新影响 0 行即「未藏/已被并发取消」，直接返回不扣计数 */
    @Transactional(rollbackFor = Exception.class)
    public void uncollect(Long qid, Long userId) {
        requireQuestion(qid);
        if (collectRepository.softDelete(userId, qid) == 0) {
            return;
        }
        questionRepository.incrCollectCount(qid, -1);
    }

    // ==================== 私有工具 ====================

    private QaQuestion requireQuestion(Long id) {
        if (id == null) {
            throw new ServiceException("问题ID不能为空");
        }
        QaQuestion q = questionRepository.selectById(id);
        if (q == null) {
            throw new ServiceException("问题不存在或已删除");
        }
        return q;
    }

    private static String validateTitle(String title) {
        if (!StringUtils.hasText(title)) {
            throw new ServiceException("问题标题不能为空");
        }
        String trimmed = title.trim();
        if (trimmed.length() > TITLE_MAX) {
            throw new ServiceException("问题标题不能超过" + TITLE_MAX + "字");
        }
        return trimmed;
    }

    /** 正文校验：原样长度上限→抽纯文本非空；返回检索用纯文本 */
    private static String validateContent(String html) {
        if (html != null && html.length() > CONTENT_MAX) {
            throw new ServiceException("问题正文不能超过" + CONTENT_MAX + "字");
        }
        String contentText = stripHtml(html);
        if (!StringUtils.hasText(contentText)) {
            throw new ServiceException("问题正文不能为空");
        }
        return contentText;
    }

    private QaCategory requireEnabledCategory(Long categoryId) {
        if (categoryId == null) {
            throw new ServiceException("请选择问题分类");
        }
        QaCategory category = categoryRepository.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("分类不存在或已删除");
        }
        if (!CATEGORY_ENABLED.equals(category.getStatus())) {
            throw new ServiceException("分类已停用，请选择其他分类");
        }
        return category;
    }

    /** 标签规范化：trim/去空/去重（保序），≤5 个、每个≤20 字 */
    private static List<String> normalizeTags(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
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
        return new ArrayList<>(names);
    }

    /** 按名找或建标签（useCount 初始 0），返回与入参同序的 id 列表；不动 useCount（增减由调用方按差量编排） */
    private List<Long> resolveTagIds(List<String> names, Long userId) {
        List<Long> ids = new ArrayList<>(names.size());
        for (String name : names) {
            QaTag tag = tagRepository.selectByName(name);
            if (tag == null) {
                QaTag created = new QaTag();
                created.setName(name);
                created.setUseCount(0);
                created.setDelFlag(NOT_DELETED);
                created.setCreateBy(userId);
                created.setCreateTime(LocalDateTime.now());
                if (tagRepository.insertIfAbsent(created)) {
                    ids.add(created.getId());
                    continue;
                }
                // 并发下同名标签已被其他请求创建：ON CONFLICT 未插入，重查取回对方 id
                tag = tagRepository.selectByName(name);
                if (tag == null) {
                    throw new ServiceException("标签创建失败，请重试");
                }
            }
            ids.add(tag.getId());
        }
        return ids;
    }

    /**
     * 去标签抽纯文本（供 ILIKE/pg_trgm 检索）。
     * 20261126-chenweihua：grep 核实仓内无 jsoup 依赖，按需求说明裁决用正则私有方法，不新引依赖；
     * 先剥标签再还原常见实体（&amp; 最后还原，避免二次转义链），空白折叠为单空格。
     */
    private static String stripHtml(String html) {
        if (html == null) {
            return "";
        }
        String text = html.replaceAll("<[^>]+>", " ");
        // 清洗后 &nbsp; 可能已是字面量 NBSP（U+00A0），Java \s 不匹配它，先归一为普通空格
        text = text.replace('\u00A0', ' ')
                .replace("&#160;", " ")
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&amp;", "&");
        return text.replaceAll("\\s+", " ").trim();
    }

    private static int normalizePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return 10;
        }
        return Math.min(pageSize, PAGE_SIZE_MAX);
    }

    /** 单个作者姓名（close 退还流水用）：走组装器的用户端口，单 id 不构成 N+1 */
    private String authorName(Long authorId) {
        return assembler.userName(authorId);
    }
}
