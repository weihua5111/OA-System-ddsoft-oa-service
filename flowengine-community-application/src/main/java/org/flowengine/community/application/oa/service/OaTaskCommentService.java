package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import java.util.List;
import java.util.Map;

/**
 * OA任务评论服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskCommentService {

    IPage<Map<String, Object>> findCommentPage(String taskId, int pageNo, int pageSize);

    List<Map<String, Object>> findCommentList(String taskId);

    Map<String, Object> findCommentDetail(String id);

    List<Map<String, Object>> findCommentTree(String taskId);

    String createComment(Map<String, Object> data, String userId, String userName, String userPhoto);

    String replyComment(Map<String, Object> data, String userId, String userName, String userPhoto);

    void updateComment(String id, String content, String userId);

    void deleteComment(String id, String userId);

    void likeComment(String id);

    void unlikeComment(String id);
}
