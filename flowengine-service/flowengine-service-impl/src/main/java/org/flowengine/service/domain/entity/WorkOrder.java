package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 工单实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("service_work_order")
public class WorkOrder extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long id;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 优先级 (1-低 2-中 3-高 4-紧急) */
    private Integer priority;

    /** 状态 (1-待处理 2-处理中 3-已完成 4-已关闭 5-已撤销) */
    private Integer state;

    /** 期望完成时间 */
    private LocalDateTime expectTime;

    /** 处理人ID */
    private Long handleUserId;

    /** 处理人名称 */
    private String handleUserName;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 来源 (1-用户提交 2-系统创建) */
    private Integer source;

    /** 工单编号 */
    private String orderNo;

    /** 提交用户ID */
    private Long userId;

    /** 提交用户名称 */
    private String userName;

    /** 提交用户电话 */
    private String userPhone;

    /** 提交用户邮箱 */
    private String userEmail;

    /** 删除标志 (0-存在 1-删除) */
    private String delFlag;

    public static final int PRIORITY_LOW = 1;
    public static final int PRIORITY_MEDIUM = 2;
    public static final int PRIORITY_HIGH = 3;
    public static final int PRIORITY_URGENT = 4;

    public static final int STATE_PENDING = 1;
    public static final int STATE_PROCESSING = 2;
    public static final int STATE_COMPLETED = 3;
    public static final int STATE_CLOSED = 4;
    public static final int STATE_CANCELLED = 5;

    public static final int SOURCE_USER = 1;
    public static final int SOURCE_SYSTEM = 2;
}
