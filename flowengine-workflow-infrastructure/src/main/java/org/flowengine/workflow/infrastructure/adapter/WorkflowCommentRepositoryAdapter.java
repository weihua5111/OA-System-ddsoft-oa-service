package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WorkflowComment;
import org.flowengine.workflow.domain.repository.WorkflowCommentRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.CommentMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CommentPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程评论仓储适配器实现
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class WorkflowCommentRepositoryAdapter implements WorkflowCommentRepository {

    private final CommentMapper commentMapper;

    @Override
    public WorkflowComment save(WorkflowComment comment) {
        CommentPO po = convertToPO(comment);
        commentMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<WorkflowComment> findById(String commentId) {
        if (commentId == null || commentId.isBlank()) {
            return Optional.empty();
        }
        CommentPO po = commentMapper.selectById(Long.parseLong(commentId));
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<WorkflowComment> findByInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return List.of();
        }
        List<CommentPO> pos = commentMapper.selectByInstId(instId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public List<WorkflowComment> findByPid(String pid) {
        if (pid == null || pid.isBlank()) {
            return List.of();
        }
        List<CommentPO> pos = commentMapper.selectByPid(pid);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public List<WorkflowComment> findMainCommentsByInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return List.of();
        }
        List<CommentPO> pos = commentMapper.selectMainCommentsByInstId(instId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public void delete(String commentId) {
        if (commentId != null && !commentId.isBlank()) {
            commentMapper.deleteById(Long.parseLong(commentId));
        }
    }

    @Override
    public void deleteByInstId(String instId) {
        if (instId != null && !instId.isBlank()) {
            // 通过 delFlag 标记删除，不物理删除
            commentMapper.deleteByInstId(instId);
        }
    }

    /**
     * PO 转 领域模型
     */
    private WorkflowComment convertToDomain(CommentPO po) {
        if (po == null) {
            return null;
        }
        return WorkflowComment.builder()
                .id(po.getId())
                .commentId(po.getCommentId())
                .pid(po.getPid())
                .idx(po.getIdx())
                .instId(po.getInstId())
                .stepId(po.getStepId())
                .content(po.getContent())
                .loginName(po.getLoginName())
                .userName(po.getUserName())
                .postTime(po.getPostTime())
                .delFlag(po.getDelFlag())
                .opinionType(po.getOpinionType())
                .score(po.getScore())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private CommentPO convertToPO(WorkflowComment comment) {
        if (comment == null) {
            return null;
        }
        CommentPO po = new CommentPO();
        po.setId(comment.getId());
        po.setCommentId(comment.getCommentId());
        po.setPid(comment.getPid());
        po.setIdx(comment.getIdx());
        po.setInstId(comment.getInstId());
        po.setStepId(comment.getStepId());
        po.setContent(comment.getContent());
        po.setLoginName(comment.getLoginName());
        po.setUserName(comment.getUserName());
        po.setPostTime(comment.getPostTime());
        po.setDelFlag(comment.getDelFlag());
        po.setOpinionType(comment.getOpinionType());
        po.setScore(comment.getScore());
        return po;
    }
}