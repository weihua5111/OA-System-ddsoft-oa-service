package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskCommentCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCommentVO;

import java.util.List;
import java.util.Map;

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

    /**
     * AI 能力入口（任务域 G3）：为可见任务添加评论。
     *
     * <p>等价于 task.comment.add 直写语义：校验租户、任务存在且当前用户可见
     * （负责人 / 创建人 / createBy / 任务成员），写入评论并补发通知与操作日志。
     */
    Map<String, Object> addCommentFromCapability(String tenantId, Long userId, String userName, Long taskId, String content);
}
