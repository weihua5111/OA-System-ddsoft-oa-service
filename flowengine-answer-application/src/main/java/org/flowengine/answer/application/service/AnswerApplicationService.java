package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.application.dto.AnswerPublishCmd;
import org.flowengine.answer.application.dto.AnswerVO;
import org.flowengine.answer.application.support.AnswerAssembler;
import org.flowengine.answer.application.support.HtmlSanitizer;
import org.flowengine.answer.application.support.NoticeSender;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;
import org.flowengine.answer.domain.entity.QaLike;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.enums.QuestionStatus;
import org.flowengine.answer.domain.enums.TargetType;
import org.flowengine.answer.domain.repository.AnswerRepository;
import org.flowengine.answer.domain.repository.CommentRepository;
import org.flowengine.answer.domain.repository.InviteRepository;
import org.flowengine.answer.domain.repository.LikeRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.community.application.community.service.PointsService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 回答应用服务（Task 7，设计书 §4.2/§4.4）——问答核心账务。
 * 20261126-chenweihua：只注入 Repository 端口 + PointsService/UserService/NoticeSender，
 * 不出现任何 *Mapper（ArchUnit R4）；事务注解只放本层 public 写方法；通知走 NoticeSender afterCommit。
 *
 * <p>积分口径：发布回答 +5（QA_ANSWER）；回答被采纳 +10（QA_ACCEPTED）；点赞不计分。
 * 采纳更换转移（需求说明伪码逐字落地，单事务）：幂等（同 aid 直返）→旧回答扣回 10 采纳奖励
 * （settled 时再扣 bountyPoints）→clearAccepted+markAccepted→changeAccepted→新回答 grantReward +10
 * →active 时 settleAnswer+markBountySettled / settled 时 grantReward QA_BOUNTY→updateAccepted→通知。
 * 所有积分调用 remark 带 qid/aid（控制器裁决：流水可追溯）。
 *
 * <p>delete 边界（控制器裁决）：级联软删该回答的评论（T4 挂账闭环）+ incrAnswerCount(-1)；
 * 被采纳回答被删时 acceptedAnswerId 置空，status 仅 resolved 回 open、closed 保持 closed；
 * 设计书「悬赏已结算不追回」边界修订为「作者自删被采纳回答时扣回，防双发」：
 * settled 先扣回悬赏，采纳奖励 10 无论悬赏状态均扣回；bountyStatus 保持 settled，
 * 再采纳他人时走 settled 直发分支给新回答者，账务净发放一次。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnswerApplicationService {

    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final CommentRepository commentRepository;
    private final LikeRepository likeRepository;
    private final InviteRepository inviteRepository;
    private final PointsService pointsService;
    private final UserService userService;
    private final NoticeSender noticeSender;

    /** 发布回答行为积分（§4.4） */
    private static final int QA_ANSWER_POINTS = 5;
    /** 回答被采纳行为积分（§4.4） */
    private static final int QA_ACCEPTED_POINTS = 10;
    /** 正文原样上限：content 为 text 列不设库约束，应用层挡超长 HTML 防存储/渲染放大 */
    private static final int CONTENT_MAX = 50000;
    /** 分页上限（设计书 §4.2 分页一律带上限） */
    private static final int PAGE_SIZE_MAX = 100;
    private static final String NOT_DELETED = "0";
    private static final String ACCEPTED = "1";
    private static final String BOUNTY_ACTIVE = "active";
    private static final String BOUNTY_SETTLED = "settled";

    // ==================== 发布 ====================

    /**
     * 发布回答：assertAnswerable→insert→incrAnswerCount(+1)→QA_ANSWER +5→markAnswered→通知提问者。
     * 全程同事务，任一步失败整体回滚；自答自问不发通知（自己不收自己的回答通知）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publish(AnswerPublishCmd cmd, Long userId, String userName) {
        if (cmd == null) {
            throw new ServiceException("回答信息不能为空");
        }
        Long qid = parseQuestionId(cmd.getQuestionId());
        QaQuestion q = requireQuestion(qid);
        q.assertAnswerable();
        String content = HtmlSanitizer.sanitize(cmd.getContent());
        String contentText = validateContent(content);
        // 一人一答：无此守卫时同一用户可对同一问题反复发布，每次都领 QA_ANSWER +5（刷分）
        if (answerRepository.countByQuestionAndAuthor(qid, userId) > 0) {
            throw new ServiceException("你已回答过该问题，请编辑原回答");
        }

        QaAnswer a = new QaAnswer();
        a.setQuestionId(qid);
        a.setContent(content);
        a.setContentText(contentText);
        a.setAuthorId(userId);
        a.setLikeCount(0);
        a.setIsAccepted("0");
        a.setAttachments(cmd.getAttachments() == null || cmd.getAttachments().isEmpty()
                ? "[]" : JsonUtils.toJsonString(cmd.getAttachments()));
        a.setDelFlag(NOT_DELETED);
        a.setCreateBy(userId);
        a.setCreateTime(LocalDateTime.now());
        // insert 由雪花 id 回填实体——先落库拿 aid，积分流水与通知才可引用
        try {
            answerRepository.insert(a);
        } catch (DuplicateKeyException e) {
            // 上面的计数守卫在并发下不是原子的，唯一索引 uq_qa_answer_author 兜底
            throw new ServiceException("你已回答过该问题，请编辑原回答");
        }
        Long aid = a.getId();

        questionRepository.incrAnswerCount(qid, 1);
        pointsService.grantReward(userId, userName, "QA_ANSWER", aid, QA_ANSWER_POINTS,
                "发布回答 qid=" + qid + " aid=" + aid);
        inviteRepository.markAnswered(qid, userId);
        if (!userId.equals(q.getAuthorId())) {
            noticeSender.sendQuestionNotice("你的问题「" + q.getTitle() + "」有了新回答",
                    q.getAuthorId(), userId, qid);
        }
        return aid;
    }

    // ==================== 查询 ====================

    /**
     * 详情页回答分页：采纳置顶排序在仓储（is_accepted DESC, like_count DESC, create_time ASC）；
     * 姓名/已赞标记批量组装禁 N+1，未登录视角 isLiked 恒 false 不打点赞表。
     */
    public PageResult<AnswerVO> pageByQuestion(Long qid, int pageNum, int pageSize, Long viewerId) {
        if (qid == null) {
            throw new ServiceException("问题ID不能为空");
        }
        int pn = Math.max(1, pageNum);
        int ps = pageSize < 1 ? 10 : Math.min(pageSize, PAGE_SIZE_MAX);
        PageResult<QaAnswer> p = answerRepository.pageByQuestion(qid, pn, ps);
        List<QaAnswer> answers = p.getRows();
        if (answers.isEmpty()) {
            return PageResult.empty(pn, ps);
        }

        Set<Long> authorIds = new LinkedHashSet<>();
        List<Long> answerIds = new ArrayList<>(answers.size());
        for (QaAnswer a : answers) {
            answerIds.add(a.getId());
            if (a.getAuthorId() != null) {
                authorIds.add(a.getAuthorId());
            }
        }
        Map<Long, String> names = userNames(new ArrayList<>(authorIds));
        Set<Long> liked = viewerId == null ? Set.of()
                : likeRepository.selectLikedTargetIds(viewerId, TargetType.ANSWER.getCode(), answerIds);

        List<AnswerVO> vos = new ArrayList<>(answers.size());
        for (QaAnswer a : answers) {
            AnswerVO vo = new AnswerVO();
            vo.setId(AnswerAssembler.idStr(a.getId()));
            vo.setQuestionId(AnswerAssembler.idStr(a.getQuestionId()));
            vo.setContent(a.getContent());
            vo.setAuthorId(AnswerAssembler.idStr(a.getAuthorId()));
            vo.setAuthorName(names.get(a.getAuthorId()));
            vo.setLikeCount(a.getLikeCount() == null ? 0 : a.getLikeCount());
            vo.setIsAccepted(ACCEPTED.equals(a.getIsAccepted()));
            vo.setIsLiked(liked.contains(a.getId()));
            vo.setAttachments(AnswerAssembler.parseAttachments(a.getAttachments()));
            vo.setCreateTime(AnswerAssembler.formatTime(a.getCreateTime()));
            vos.add(vo);
        }
        return PageResult.of(vos, p.getTotal(), pn, ps);
    }

    /**
     * 我的回答分页（Task 10 补——T6 需求说明把 myAnswers 划给 Task 7，T7 落地时遗漏，此处闭环）。
     * 问题标题一次 selectByIds 批量回查、姓名一次 selectListByIds、已赞标记一次批量查询，禁 N+1；
     * 问题已删标题留空（软删后 selectByIds 查不到，回答仍如实展示）。
     */
    public PageResult<AnswerVO> myAnswers(Long userId, int pageNum, int pageSize) {
        if (userId == null) {
            throw new ServiceException("用户ID不能为空");
        }
        int pn = Math.max(1, pageNum);
        int ps = pageSize < 1 ? 10 : Math.min(pageSize, PAGE_SIZE_MAX);
        PageResult<QaAnswer> p = answerRepository.pageByAuthor(userId, pn, ps);
        List<QaAnswer> answers = p.getRows();
        if (answers.isEmpty()) {
            return PageResult.empty(pn, ps);
        }

        Set<Long> questionIds = new LinkedHashSet<>();
        List<Long> answerIds = new ArrayList<>(answers.size());
        for (QaAnswer a : answers) {
            answerIds.add(a.getId());
            if (a.getQuestionId() != null) {
                questionIds.add(a.getQuestionId());
            }
        }
        Map<Long, String> titles = new HashMap<>();
        if (!questionIds.isEmpty()) {
            for (QaQuestion q : questionRepository.selectByIds(new ArrayList<>(questionIds))) {
                titles.put(q.getId(), q.getTitle());
            }
        }
        String authorName = userNames(List.of(userId)).getOrDefault(userId, "");
        Set<Long> liked = likeRepository.selectLikedTargetIds(userId, TargetType.ANSWER.getCode(), answerIds);

        List<AnswerVO> vos = new ArrayList<>(answers.size());
        for (QaAnswer a : answers) {
            AnswerVO vo = new AnswerVO();
            vo.setId(AnswerAssembler.idStr(a.getId()));
            vo.setQuestionId(AnswerAssembler.idStr(a.getQuestionId()));
            vo.setQuestionTitle(titles.get(a.getQuestionId()));
            vo.setContent(a.getContent());
            vo.setAuthorId(AnswerAssembler.idStr(a.getAuthorId()));
            vo.setAuthorName(authorName);
            vo.setLikeCount(a.getLikeCount() == null ? 0 : a.getLikeCount());
            vo.setIsAccepted(ACCEPTED.equals(a.getIsAccepted()));
            vo.setIsLiked(liked.contains(a.getId()));
            vo.setAttachments(AnswerAssembler.parseAttachments(a.getAttachments()));
            vo.setCreateTime(AnswerAssembler.formatTime(a.getCreateTime()));
            vos.add(vo);
        }
        return PageResult.of(vos, p.getTotal(), pn, ps);
    }

    // ==================== 编辑 / 删除 ====================

    /** 编辑回答：仅作者本人（设计书 §4.2）；updateContent 只 set 内容/附件列，不挪问题 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, AnswerPublishCmd cmd, Long userId) {
        if (cmd == null) {
            throw new ServiceException("编辑信息不能为空");
        }
        QaAnswer a = requireAnswer(id);
        assertAuthor(a, userId);
        // closed 为终态只读：问题关闭后其下回答一并冻结（与新回答禁入同口径）
        QaQuestion parent = questionRepository.selectById(a.getQuestionId());
        if (parent == null) {
            throw new ServiceException("问题不存在或已删除");
        }
        if (QuestionStatus.CLOSED.getCode().equals(parent.getStatus())) {
            throw new ServiceException("问题已关闭，禁止编辑回答");
        }
        String content = HtmlSanitizer.sanitize(cmd.getContent());
        String contentText = validateContent(content);
        a.setContent(content);
        a.setContentText(contentText);
        // 绝不能写 NULL：qa_answer.attachments 是 NOT NULL DEFAULT '[]'，
        // UPDATE 显式 set(null) 生成的 SQL NULL 会直接撞约束 —— 清空附件再保存必 500
        a.setAttachments(cmd.getAttachments() == null || cmd.getAttachments().isEmpty()
                ? "[]" : JsonUtils.toJsonString(cmd.getAttachments()));
        a.setUpdateBy(userId);
        answerRepository.updateContent(a);
    }

    /**
     * 删除回答（软删）：仅作者本人；级联软删该回答的评论（T4 挂账闭环）+ incrAnswerCount(-1)。
     * 被采纳回答被删：acceptedAnswerId 置空（updateAccepted 的 LambdaUpdateWrapper
     * 显式 .set 可写 null，已核实 QuestionRepositoryImpl 实现）；status 仅 resolved 回 open，
     * closed 保持 closed（裁决A：关闭是提问者主动终态，删回答不能把已关闭问题重开）。
     * 积分扣回（裁决B，设计书「悬赏已结算不追回」边界修订为「作者自删被采纳回答时扣回，防双发」）：
     * settled 先扣回悬赏、采纳奖励 10 无论悬赏状态均扣回——若不扣回，再采纳他人时 settled
     * 直发分支会给新回答者再发一份，账务净发放两次；bountyStatus 保持 settled 不变，
     * 扣回后再采纳走直发分支给新回答者，净发放恰一次。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long userId) {
        QaAnswer a = requireAnswer(id);
        assertAuthor(a, userId);
        commentRepository.softDeleteByTarget(TargetType.ANSWER.getCode(), id);
        likeRepository.softDeleteByTarget(TargetType.ANSWER.getCode(), id);
        // 条件软删影响 0 行 = 已被并发删除：直接返回，绝不再走扣回账务（防双扣）
        if (answerRepository.softDeleteById(id) == 0) {
            return;
        }
        questionRepository.incrAnswerCount(a.getQuestionId(), -1);
        if (ACCEPTED.equals(a.getIsAccepted())) {
            QaQuestion q = questionRepository.selectById(a.getQuestionId());
            if (q != null && id.equals(q.getAcceptedAnswerId())) {
                Long qid = a.getQuestionId();
                String authorName = userNames(List.of(userId)).getOrDefault(userId, "");
                if (BOUNTY_SETTLED.equals(q.getBountyStatus())) {
                    pointsService.revokeSettle(userId, authorName, qid, bountyPoints(q),
                            "删除被采纳回答扣回悬赏 qid=" + qid + " aid=" + id);
                }
                pointsService.revokeSettle(userId, authorName, id, QA_ACCEPTED_POINTS,
                        "删除被采纳回答扣回采纳奖励 qid=" + qid + " aid=" + id);
                q.setAcceptedAnswerId(null);
                if (QuestionStatus.RESOLVED.getCode().equals(q.getStatus())) {
                    q.setStatus(QuestionStatus.OPEN.getCode());
                }
                // bountyStatus 原样保留：settled 已扣回、再采纳直发净发放一次；active 仍可采纳或到期退还
                questionRepository.updateAccepted(q);
            }
        }
    }

    // ==================== 采纳 / 更换采纳（核心转移，单事务） ====================

    /**
     * 采纳/更换采纳：需求说明伪码逐字落地。closed 先拒（控制器裁决：先状态后权限）；
     * 同 aid 幂等直返零记账；更换时旧作者扣回（10 + settled 悬赏）、新作者发放（10 + 悬赏），
     * active 首采走 settleAnswer 解冻结算，settled 更换走 grantReward 直发（不再动冻结侧）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long qid, Long aid, Long operatorId, String operatorName) {
        // FOR UPDATE 行锁：并发采纳/更换采纳串行化，防两次请求都读到 acceptedAnswerId=null 后双发积分
        QaQuestion q = requireQuestionForUpdate(qid);
        if (QuestionStatus.CLOSED.getCode().equals(q.getStatus())) {
            throw new ServiceException("问题已关闭，禁止采纳");
        }
        q.assertAcceptableBy(operatorId);
        if (aid != null && aid.equals(q.getAcceptedAnswerId())) {
            return;
        }
        QaAnswer newAns = answerRepository.selectById(aid);
        if (newAns == null || !qid.equals(newAns.getQuestionId())) {
            throw new ServiceException("回答不存在或不属于该问题");
        }
        QaAnswer oldAns = q.getAcceptedAnswerId() == null
                ? null : answerRepository.selectById(q.getAcceptedAnswerId());

        // 姓名批量取（新旧回答者一次 selectListByIds，禁 N+1）
        List<Long> authorIds = new ArrayList<>(2);
        if (oldAns != null && oldAns.getAuthorId() != null) {
            authorIds.add(oldAns.getAuthorId());
        }
        if (newAns.getAuthorId() != null && !authorIds.contains(newAns.getAuthorId())) {
            authorIds.add(newAns.getAuthorId());
        }
        Map<Long, String> names = userNames(authorIds);

        if (oldAns != null) {
            Long oldAid = oldAns.getId();
            String oldName = names.getOrDefault(oldAns.getAuthorId(), "");
            pointsService.revokeSettle(oldAns.getAuthorId(), oldName, oldAid, QA_ACCEPTED_POINTS,
                    "采纳更换扣回采纳奖励 qid=" + qid + " aid=" + oldAid);
            if (BOUNTY_SETTLED.equals(q.getBountyStatus())) {
                pointsService.revokeSettle(oldAns.getAuthorId(), oldName, qid, bountyPoints(q),
                        "采纳更换扣回悬赏 qid=" + qid + " aid=" + oldAid);
            }
        }
        answerRepository.clearAccepted(qid);
        answerRepository.markAccepted(aid);
        q.changeAccepted(aid);
        String newName = names.getOrDefault(newAns.getAuthorId(), "");
        pointsService.grantReward(newAns.getAuthorId(), newName, "QA_ACCEPTED", aid, QA_ACCEPTED_POINTS,
                "回答被采纳 qid=" + qid + " aid=" + aid);
        if (BOUNTY_ACTIVE.equals(q.getBountyStatus())) {
            pointsService.settleAnswer(q.getAuthorId(), newAns.getAuthorId(), qid, aid,
                    bountyPoints(q), operatorName, newName);
            q.markBountySettled();
        } else if (BOUNTY_SETTLED.equals(q.getBountyStatus())) {
            pointsService.grantReward(newAns.getAuthorId(), newName, "QA_BOUNTY", aid, bountyPoints(q),
                    "采纳更换悬赏转移 qid=" + qid + " aid=" + aid);
        }
        questionRepository.updateAccepted(q);
        if (!newAns.getAuthorId().equals(operatorId)) {
            noticeSender.sendQuestionNotice("你在问题「" + q.getTitle() + "」下的回答被采纳",
                    newAns.getAuthorId(), operatorId, qid);
        }
    }

    // ==================== 点赞 / 取消（幂等，不计积分） ====================

    /** 点赞：ON CONFLICT DO NOTHING 单语句幂等；插入成功才 +1 */
    @Transactional(rollbackFor = Exception.class)
    public void like(Long aid, Long userId) {
        requireAnswer(aid);
        QaLike like = new QaLike();
        like.setUserId(userId);
        like.setTargetType(TargetType.ANSWER.getCode());
        like.setTargetId(aid);
        like.setDelFlag(NOT_DELETED);
        like.setCreateBy(userId);
        like.setCreateTime(LocalDateTime.now());
        if (likeRepository.insertIfAbsent(like)) {
            answerRepository.incrLikeCount(aid, 1);
        }
    }

    /** 取消点赞：条件更新影响 0 行即未赞/已被并发取消，直接返回不扣计数 */
    @Transactional(rollbackFor = Exception.class)
    public void unlike(Long aid, Long userId) {
        requireAnswer(aid);
        if (likeRepository.softDelete(userId, TargetType.ANSWER.getCode(), aid) == 0) {
            return;
        }
        answerRepository.incrLikeCount(aid, -1);
    }

    // ==================== 私有工具 ====================

    private QaQuestion requireQuestion(Long id) {
        if (id == null) {
            throw new ServiceException("问题ID不能为空");
        }
        QaQuestion q = questionRepository.selectById(id);
        if (q == null) {
            throw new ServiceException("问题不存在");
        }
        return q;
    }

    /** 行锁读取问题（须在 @Transactional 内调用，锁持有到事务提交） */
    private QaQuestion requireQuestionForUpdate(Long id) {
        if (id == null) {
            throw new ServiceException("问题ID不能为空");
        }
        QaQuestion q = questionRepository.selectByIdForUpdate(id);
        if (q == null) {
            throw new ServiceException("问题不存在");
        }
        return q;
    }

    private QaAnswer requireAnswer(Long id) {
        if (id == null) {
            throw new ServiceException("回答ID不能为空");
        }
        QaAnswer a = answerRepository.selectById(id);
        if (a == null) {
            throw new ServiceException("回答不存在或已删除");
        }
        return a;
    }

    private static void assertAuthor(QaAnswer a, Long userId) {
        if (a.getAuthorId() == null || !a.getAuthorId().equals(userId)) {
            throw new ServiceException("仅回答作者可操作该回答");
        }
    }

    private static Long parseQuestionId(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new ServiceException("问题ID不能为空");
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("问题ID格式不正确");
        }
    }

    private static int bountyPoints(QaQuestion q) {
        return q.getBountyPoints() == null ? 0 : q.getBountyPoints();
    }

    /** 批量姓名（nickName 优先，userName 兜底）：一次 selectListByIds，空集合短路不打库 */
    private Map<Long, String> userNames(List<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        if (userIds.isEmpty()) {
            return names;
        }
        List<UserDTO> users = userService.selectListByIds(userIds);
        if (users != null) {
            for (UserDTO u : users) {
                names.put(u.getUserId(),
                        StringUtils.hasText(u.getNickName()) ? u.getNickName() : u.getUserName());
            }
        }
        return names;
    }

    /** 正文校验：原样长度上限→抽纯文本非空；返回检索用纯文本 */
    private static String validateContent(String html) {
        if (html != null && html.length() > CONTENT_MAX) {
            throw new ServiceException("回答正文不能超过" + CONTENT_MAX + "字");
        }
        String contentText = stripHtml(html);
        if (!StringUtils.hasText(contentText)) {
            throw new ServiceException("回答正文不能为空");
        }
        return contentText;
    }

    /**
     * 去标签抽纯文本（供 ILIKE/pg_trgm 检索），与 QuestionApplicationService 同口径：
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
}
