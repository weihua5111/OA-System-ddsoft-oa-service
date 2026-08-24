package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskCommentCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCommentVO;

import java.util.List;

public interface OaTaskCommentService {

    List<OaTaskCommentVO> getCommentTree(Long taskId);

    List<OaTaskCommentVO> getCommentPage(Long taskId, int pageNo, int pageSize);

    Long createComment(OaTaskCommentCreateDTO dto, Long userId, String userName, String userPhoto);

    Long replyComment(Long parentId, OaTaskCommentCreateDTO dto, Long userId, String userName, String userPhoto);

    void updateComment(Long id, String comment, Long userId);

    void deleteComment(Long id, Long userId);

    void likeComment(Long id);

    void unlikeComment(Long id);

    void batchDeleteComments(List<Long> ids, Long userId);
}
