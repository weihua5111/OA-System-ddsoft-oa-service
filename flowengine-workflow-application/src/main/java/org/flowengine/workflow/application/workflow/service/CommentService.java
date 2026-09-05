package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.CommentVO;
import org.flowengine.workflow.domain.model.instance.WorkflowComment;
import org.flowengine.workflow.domain.repository.WorkflowCommentRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 评论服务
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 重构：移除对 CommentMapper 和 CommentPO 的直接依赖，使用 WorkflowCommentRepository 和 WorkflowComment 领域模型
 */
@Service
@RequiredArgsConstructor
public class CommentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommentService.class);

    private final WorkflowCommentRepository commentRepository;

    /**
     * 获取流程的评论列表
     */
    public List<CommentVO> getCommentsByInstId(String instId) {
        List<WorkflowComment> comments = commentRepository.findByInstId(instId);
        return comments.stream()
                .map(this::toCommentVO)
                .collect(Collectors.toList());
    }

    /**
     * 获取主评论及其回复
     */
    public List<CommentVO> getMainComments(String instId) {
        List<WorkflowComment> comments = commentRepository.findMainCommentsByInstId(instId);
        return comments.stream()
                .map(this::toCommentVO)
                .collect(Collectors.toList());
    }

    /**
     * 获取意见列表
     */
    public List<CommentVO> getOpinions(String instanceId, String stepId) {
        List<WorkflowComment> comments = commentRepository.findByInstId(instanceId);
        return comments.stream()
                .map(this::toCommentVO)
                .collect(Collectors.toList());
    }

    /**
     * 添加评论
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO addComment(WorkflowComment comment) {
        log.info("添加评论: instId={}, content={}", comment.getInstId(), comment.getContent());
        comment.setCommentId(UUID.randomUUID().toString());
        comment.setPostTime(LocalDateTime.now());
        comment.setDelFlag(0);
        if (comment.getIdx() == null) {
            comment.setIdx(0);
        }
        WorkflowComment saved = commentRepository.save(comment);
        return toCommentVO(saved);
    }

    /**
     * 添加评论（从VO）
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO addCommentFromVO(CommentVO vo) {
        WorkflowComment comment = WorkflowComment.builder()
                .instId(vo.getInstId())
                .content(vo.getContent())
                .userName(vo.getUserName())
                .build();
        return addComment(comment);
    }

    /**
     * 回复评论
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO replyComment(String pid, WorkflowComment comment) {
        log.info("回复评论: pid={}, content={}", pid, comment.getContent());
        comment.setPid(pid);
        comment.setIdx(0);
        return addComment(comment);
    }

    /**
     * 回复评论（从VO）
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO replyCommentFromVO(String pid, CommentVO vo) {
        WorkflowComment comment = WorkflowComment.builder()
                .instId(vo.getInstId())
                .content(vo.getContent())
                .userName(vo.getUserName())
                .build();
        return replyComment(pid, comment);
    }

    /**
     * 删除评论
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(String commentId) {
        log.info("删除评论: commentId={}", commentId);
        commentRepository.delete(commentId);
    }

    /**
     * 更新评论
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO updateComment(String commentId, String content) {
        log.info("更新评论: commentId={}, content={}", commentId, content);
        WorkflowComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new WorkflowBusinessException("评论不存在: " + commentId));
        comment.setContent(content);
        WorkflowComment updated = commentRepository.save(comment);
        return toCommentVO(updated);
    }

    /**
     * 添加意见评分
     */
    @Transactional(rollbackFor = Exception.class)
    public void addOpinionScore(String opinionId, Integer score) {
        log.info("添加意见评分: opinionId={}, score={}", opinionId, score);
        WorkflowComment comment = commentRepository.findById(opinionId)
                .orElseThrow(() -> new WorkflowBusinessException("意见不存在: " + opinionId));
        comment.setScore(score);
        commentRepository.save(comment);
    }

    /**
     * 领域模型转VO
     */
    private CommentVO toCommentVO(WorkflowComment comment) {
        if (comment == null) {
            return null;
        }
        CommentVO vo = new CommentVO();
        vo.setId(comment.getId());
        vo.setCommentId(comment.getCommentId());
        vo.setPid(comment.getPid());
        vo.setIdx(comment.getIdx());
        vo.setInstId(comment.getInstId());
        vo.setStepId(comment.getStepId());
        vo.setContent(comment.getContent());
        vo.setLoginName(comment.getLoginName());
        vo.setUserName(comment.getUserName());
        vo.setPostTime(comment.getPostTime());
        vo.setDelFlag(comment.getDelFlag());
        vo.setOpinionType(comment.getOpinionType());
        vo.setScore(comment.getScore());
        return vo;
    }
}
