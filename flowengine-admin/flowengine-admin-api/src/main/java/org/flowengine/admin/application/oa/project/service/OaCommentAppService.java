package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * OA评论应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaCommentAppService {

    public List<CommentDTO> getComments(String taskId) {
        log.info("获取评论列表: taskId={}", taskId);
        return new ArrayList<>();
    }

    public void addComment(CommentCreateDTO dto) {
        log.info("添加评论: taskId={}, content={}", dto.getTaskId(), dto.getContent());
    }

    public void likeComment(String commentId) {
        log.info("点赞评论: commentId={}", commentId);
    }

    public void deleteComment(String id) {
        log.info("删除评论: id={}", id);
    }
}
