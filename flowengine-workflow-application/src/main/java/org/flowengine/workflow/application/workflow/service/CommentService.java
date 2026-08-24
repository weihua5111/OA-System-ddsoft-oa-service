package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.CommentVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.CommentMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CommentPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 评论服务
 */
@Service
@RequiredArgsConstructor
public class CommentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommentService.class);

    private final CommentMapper commentMapper;

    /**
     * 获取流程的评论列表
     */
    public List<CommentVO> getCommentsByInstId(String instId) {
        List<CommentPO> poList = commentMapper.selectByInstId(instId);
        return WorkflowPOConverter.INSTANCE.toCommentVOList(poList);
    }

    /**
     * 获取主评论及其回复
     */
    public List<CommentVO> getMainComments(String instId) {
        List<CommentPO> poList = commentMapper.selectMainCommentsByInstId(instId);
        return WorkflowPOConverter.INSTANCE.toCommentVOList(poList);
    }

    /**
     * 获取意见列表
     */
    public List<CommentVO> getOpinions(String instanceId, String stepId) {
        List<CommentPO> poList = commentMapper.selectByInstId(instanceId);
        return WorkflowPOConverter.INSTANCE.toCommentVOList(poList);
    }

    /**
     * 添加评论
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO addComment(CommentPO comment) {
        log.info("添加评论: instId={}, content={}", comment.getInstId(), comment.getContent());
        comment.setCommentId(UUID.randomUUID().toString());
        comment.setPostTime(LocalDateTime.now());
        comment.setDelFlag(0);
        if (comment.getIdx() == null) {
            comment.setIdx(0);
        }
        commentMapper.insert(comment);
        return WorkflowPOConverter.INSTANCE.toCommentVO(comment);
    }

    /**
     * 添加评论（从VO）
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO addCommentFromVO(CommentVO vo) {
        CommentPO po = new CommentPO();
        po.setInstId(vo.getInstId());
        po.setContent(vo.getContent());
        po.setUserName(vo.getUserName());
        return addComment(po);
    }

    /**
     * 回复评论
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO replyComment(String pid, CommentPO comment) {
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
        CommentPO po = new CommentPO();
        po.setInstId(vo.getInstId());
        po.setContent(vo.getContent());
        po.setUserName(vo.getUserName());
        return replyComment(pid, po);
    }

    /**
     * 删除评论
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(String commentId) {
        log.info("删除评论: commentId={}", commentId);
        CommentPO comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new WorkflowBusinessException("评论不存在: " + commentId);
        }
        comment.setDelFlag(1);
        commentMapper.updateById(comment);
    }

    /**
     * 更新评论
     */
    @Transactional(rollbackFor = Exception.class)
    public CommentVO updateComment(String commentId, String content) {
        log.info("更新评论: commentId={}, content={}", commentId, content);
        CommentPO comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new WorkflowBusinessException("评论不存在: " + commentId);
        }
        comment.setContent(content);
        commentMapper.updateById(comment);
        return WorkflowPOConverter.INSTANCE.toCommentVO(comment);
    }

    /**
     * 添加意见评分
     */
    @Transactional(rollbackFor = Exception.class)
    public void addOpinionScore(String opinionId, Integer score) {
        log.info("添加意见评分: opinionId={}, score={}", opinionId, score);
        CommentPO comment = commentMapper.selectById(opinionId);
        if (comment == null) {
            throw new WorkflowBusinessException("意见不存在: " + opinionId);
        }
        comment.setScore(score);
        commentMapper.updateById(comment);
    }
}
