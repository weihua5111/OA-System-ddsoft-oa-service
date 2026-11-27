package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.application.dto.CommentPublishCmd;
import org.flowengine.answer.application.dto.CommentVO;
import org.flowengine.answer.application.support.AnswerAssembler;
import org.flowengine.answer.application.support.NoticeSender;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;
import org.flowengine.answer.domain.entity.QaComment;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.enums.QuestionStatus;
import org.flowengine.answer.domain.enums.TargetType;
import org.flowengine.answer.domain.repository.AnswerRepository;
import org.flowengine.answer.domain.repository.CommentRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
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
 * 评论应用服务（Task 8，设计书 §4.2/§4.6）——问题/回答通用追问。
 * 20261126-chenweihua：只注入 Repository 端口 + UserService/NoticeSender，
 * 不出现任何 *Mapper（ArchUnit R4）；事务注解只放本层 public 写方法；通知走 NoticeSender afterCommit。
 *
 * <p>规则（需求说明逐字）：targetType 白名单 question/answer；content 非空≤1000；
 * 目标存在且未关闭——question closed 禁评，answer 所属问题 closed 也禁评；
 * replyToId 可空（存在且 targetType/targetId 必须与当前目标一致）；自评论不发通知；删除仅作者或管理员。
 * pageComments 批量 authorName + replyTo 姓名（被回复评论一次 selectByIds 回查、
 * 姓名一次 selectListByIds），禁 N+1。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommentApplicationService {

    private final CommentRepository commentRepository;
    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final UserService userService;
    private final NoticeSender noticeSender;

    /** 评论纯文本上限（qa_comment.content varchar(1000)） */
    private static final int CONTENT_MAX = 1000;
    /** 分页上限（设计书 §4.2 分页一律带上限） */
    private static final int PAGE_SIZE_MAX = 100;
    private static final String NOT_DELETED = "0";

    // ==================== 发布 ====================

    /**
     * 发布评论：白名单/长度校验→目标存在且未关闭→replyTo 存在性校验→insert→通知被评论者。
     * 被评论者口径：question 目标=提问者，answer 目标=回答作者；自评论不发；
     * 通知 contentUrl 一律锚定问题详情页（answer 目标取其所属 qid）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publishComment(CommentPublishCmd cmd, Long userId, String userName) {
        if (cmd == null) {
            throw new ServiceException("评论信息不能为空");
        }
        String targetType = requireTargetType(cmd.getTargetType());
        Long targetId = parseId(cmd.getTargetId(), "评论目标ID");
        String content = cmd.getContent() == null ? "" : cmd.getContent().trim();
        if (!StringUtils.hasText(content)) {
            throw new ServiceException("评论内容不能为空");
        }
        if (content.length() > CONTENT_MAX) {
            throw new ServiceException("评论内容不能超过1000字");
        }

        // 目标存在且未关闭；同时解出被评论者与通知锚定 qid
        Long notifyTo;
        Long qid;
        String noticeContent;
        if (TargetType.QUESTION.getCode().equals(targetType)) {
            QaQuestion q = requireQuestion(targetId);
            assertNotClosed(q);
            notifyTo = q.getAuthorId();
            qid = targetId;
            noticeContent = "你的问题「" + q.getTitle() + "」收到新评论";
        } else {
            QaAnswer a = answerRepository.selectById(targetId);
            if (a == null) {
                throw new ServiceException("回答不存在或已删除");
            }
            QaQuestion q = requireQuestion(a.getQuestionId());
            assertNotClosed(q);
            notifyTo = a.getAuthorId();
            qid = a.getQuestionId();
            noticeContent = "你在问题「" + q.getTitle() + "」下的回答收到新评论";
        }

        Long replyToId = null;
        if (StringUtils.hasText(cmd.getReplyToId())) {
            replyToId = parseId(cmd.getReplyToId(), "回复评论ID");
            QaComment reply = commentRepository.selectById(replyToId);
            if (reply == null) {
                throw new ServiceException("回复的评论不存在或已删除");
            }
            // 只能回复同一目标下的评论：跨目标引用会让评论树挂到错误的帖子/回答下
            if (!targetType.equals(reply.getTargetType()) || !targetId.equals(reply.getTargetId())) {
                throw new ServiceException("只能回复同一目标下的评论");
            }
        }

        QaComment c = new QaComment();
        c.setTargetType(targetType);
        c.setTargetId(targetId);
        c.setContent(content);
        c.setAuthorId(userId);
        c.setReplyToId(replyToId);
        c.setDelFlag(NOT_DELETED);
        c.setCreateBy(userId);
        c.setCreateTime(LocalDateTime.now());
        commentRepository.insert(c);

        // 自评论不发通知（设计书 §4.6）；afterCommit 由 NoticeSender 统一保证
        if (notifyTo != null && !notifyTo.equals(userId)) {
            noticeSender.sendQuestionNotice(noticeContent, notifyTo, userId, qid);
        }
        return c.getId();
    }

    // ==================== 查询 ====================

    /**
     * 目标评论分页：authorName + replyToName 批量组装禁 N+1——
     * 被回复评论一次 selectByIds 回查作者，全部姓名（评论作者+被回复作者）一次 selectListByIds。
     */
    public PageResult<CommentVO> pageComments(String targetType, Long targetId, int pageNum, int pageSize) {
        String type = requireTargetType(targetType);
        if (targetId == null) {
            throw new ServiceException("评论目标ID不能为空");
        }
        int pn = Math.max(1, pageNum);
        int ps = pageSize < 1 ? 10 : Math.min(pageSize, PAGE_SIZE_MAX);
        PageResult<QaComment> p = commentRepository.pageByTarget(type, targetId, pn, ps);
        List<QaComment> comments = p.getRows();
        if (comments.isEmpty()) {
            return PageResult.empty(pn, ps);
        }

        // 被回复评论批量回查（可能不在本页；已删的查不到，replyToName 留空）
        Set<Long> replyIds = new LinkedHashSet<>();
        for (QaComment c : comments) {
            if (c.getReplyToId() != null) {
                replyIds.add(c.getReplyToId());
            }
        }
        Map<Long, QaComment> replyComments = new HashMap<>();
        if (!replyIds.isEmpty()) {
            for (QaComment c : commentRepository.selectByIds(new ArrayList<>(replyIds))) {
                replyComments.put(c.getId(), c);
            }
        }

        Set<Long> authorIds = new LinkedHashSet<>();
        for (QaComment c : comments) {
            if (c.getAuthorId() != null) {
                authorIds.add(c.getAuthorId());
            }
        }
        for (QaComment c : replyComments.values()) {
            if (c.getAuthorId() != null) {
                authorIds.add(c.getAuthorId());
            }
        }
        Map<Long, String> names = userNames(new ArrayList<>(authorIds));

        List<CommentVO> vos = new ArrayList<>(comments.size());
        for (QaComment c : comments) {
            CommentVO vo = new CommentVO();
            vo.setId(AnswerAssembler.idStr(c.getId()));
            vo.setTargetType(c.getTargetType());
            vo.setTargetId(AnswerAssembler.idStr(c.getTargetId()));
            vo.setContent(c.getContent());
            vo.setAuthorId(AnswerAssembler.idStr(c.getAuthorId()));
            vo.setAuthorName(names.get(c.getAuthorId()));
            vo.setReplyToId(AnswerAssembler.idStr(c.getReplyToId()));
            QaComment reply = c.getReplyToId() == null ? null : replyComments.get(c.getReplyToId());
            vo.setReplyToName(reply == null ? null : names.get(reply.getAuthorId()));
            vo.setCreateTime(AnswerAssembler.formatTime(c.getCreateTime()));
            vos.add(vo);
        }
        return PageResult.of(vos, p.getTotal(), pn, ps);
    }

    // ==================== 删除 ====================

    /** 删除评论（软删）：作者本人或管理员（需求说明逐字） */
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long id, Long userId, boolean isAdmin) {
        if (id == null) {
            throw new ServiceException("评论ID不能为空");
        }
        QaComment c = commentRepository.selectById(id);
        if (c == null) {
            throw new ServiceException("评论不存在或已删除");
        }
        if (!isAdmin && (c.getAuthorId() == null || !c.getAuthorId().equals(userId))) {
            throw new ServiceException("仅评论作者或管理员可删除评论");
        }
        commentRepository.softDeleteById(id);
    }

    // ==================== 私有工具 ====================

    private static String requireTargetType(String targetType) {
        if (TargetType.QUESTION.getCode().equals(targetType)
                || TargetType.ANSWER.getCode().equals(targetType)) {
            return targetType;
        }
        throw new ServiceException("评论目标类型不正确");
    }

    private QaQuestion requireQuestion(Long id) {
        QaQuestion q = questionRepository.selectById(id);
        if (q == null) {
            throw new ServiceException("问题不存在");
        }
        return q;
    }

    private static void assertNotClosed(QaQuestion q) {
        if (QuestionStatus.CLOSED.getCode().equals(q.getStatus())) {
            throw new ServiceException("问题已关闭，禁止评论");
        }
    }

    private static Long parseId(String raw, String label) {
        if (!StringUtils.hasText(raw)) {
            throw new ServiceException(label + "不能为空");
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(label + "格式不正确");
        }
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
}
