package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/**
 * ct_task 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_task", autoResultMap = true)
public class CtTaskPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务流水号 */
    private String taskNo;

    /** 工作项类型码 */
    private String typeCode;

    /** 标题 */
    private String title;

    /** 描述（富文本） */
    private String description;

    /** 状态码（字符串，唯一写入口经状态机） */
    private String statusCode;

    /** 优先级 1低/2中/3高/4紧急 */
    private Integer priority;

    /** 负责人ID */
    private Long ownerId;

    /** 创建人ID */
    private Long creatorId;

    /** 父任务ID */
    private Long parentId;

    /** 根任务ID */
    private Long rootId;

    /** 层级（1基，根=1） */
    private Integer level;

    /** 任务集ID */
    private Long setId;

    /** 项目ID */
    private Long projectId;

    /** 部门ID（数据范围冗余） */
    private Long deptId;

    /** 计划开始 */
    private LocalDateTime planStart;

    /** 计划结束 */
    private LocalDateTime planEnd;

    /** 实际开始 */
    private LocalDateTime actualStart;

    /** 实际结束 */
    private LocalDateTime actualEnd;

    /** 截止时间 */
    private LocalDateTime dueDate;

    /** 完成时间 */
    private LocalDateTime completeTime;

    /** 预估工时（小数） */
    private BigDecimal estHours;

    /** 实际工时（小数，工时登记卷积） */
    private BigDecimal actualHours;

    /** 进度 0-100 */
    private Integer progress;

    /** 进度模式 MANUAL/ROLLUP/WORKLOG */
    private String progressMode;

    /** 权重（父进度卷积用） */
    private Integer weight;

    /** 风险等级 */
    private Integer riskLevel;

    /** 阻塞原因 */
    private String blockReason;

    /** 自定义字段（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String customFields;

    /** 排序 */
    private Integer sortOrder;

    /** 乐观锁版本 */
    @Version
    private Integer version;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除 0存在/1删除 */
    @TableLogic
    private Integer delFlag;

    /** 删除人 */
    private Long deleteBy;

    /** 删除时间 */
    private LocalDateTime deleteTime;

    /** 租户ID */
    private String tenantId;
}
