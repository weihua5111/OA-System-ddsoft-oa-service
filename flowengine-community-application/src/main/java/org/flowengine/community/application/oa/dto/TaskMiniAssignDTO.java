package org.flowengine.community.application.oa.dto;

/**
 * TaskMini 指派任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskMiniAssignDTO {

    /** 任务ID */
    private String id;

    /** 任务编号 */
    private String orderId;

    /** 参与人ID列表(逗号分隔) */
    private String userIds;

    /** 参与类型: 1-参与人 2-抄送人 */
    private String type;

    /** 备注 */
    private String memo;

    public TaskMiniAssignDTO() {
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

    public String getUserIds() {
        return userIds;
    }

    public void setUserIds(String userIds) {
        this.userIds = userIds;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getMemo() {
        return memo;
    }

    public void setMemo(String memo) {
        this.memo = memo;
    }
}
