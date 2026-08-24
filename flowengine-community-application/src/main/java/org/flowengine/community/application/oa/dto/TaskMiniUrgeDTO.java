package org.flowengine.community.application.oa.dto;

import java.util.Map;

/**
 * TaskMini 催办DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskMiniUrgeDTO {

    /** 任务ID */
    private String id;

    /** 任务编号 */
    private String orderId;

    /** 催办人ID */
    private String userId;

    /** 催办内容 */
    private String content;

    /** 任务标题 */
    private String title;

    public TaskMiniUrgeDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    /** 催办人ID列表 (Map类型用于模板渲染) */
    private Map<String, String> userIds;

    public Map<String, String> getUserIds() {
        return userIds;
    }

    public void setUserIds(Map<String, String> userIds) {
        this.userIds = userIds;
    }
}
