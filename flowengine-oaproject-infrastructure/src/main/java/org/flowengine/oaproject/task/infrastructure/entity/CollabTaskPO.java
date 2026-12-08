package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTask;

/**
 * 协同任务持久化实体（collab_task 表，doc §5 对齐）
 *
 * <p>状态枚举见 {@link org.flowengine.oaproject.task.common.constant.OaTaskStatus}：
 * 1草稿 2待开始 3进行中 4待提交 5待验收 6已完成 7已暂停 8已取消 9已结束。
 *
 */
@Data
@TableName(value = "collab_task", autoResultMap = true)
public class CollabTaskPO implements CollabTask, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 任务流水号 */
    private String taskNo;

    /** 任务标题 */
    private String title;

    /** 任务描述(富文本) */
    private String description;

    /** 任务类型 */
    private String type;

    /** 分类 */
    private String category;

    /** 状态(9态) */
    private Integer status;

    /** 优先级 1低/2中/3高/4紧急 */
    private Integer priority;

    /** 父任务ID */
    private Long parentId;

    /** 根任务ID */
    private Long rootId;

    /** 层级深度(<=5) */
    private Integer level;

    /** 负责人ID(主) */
    private Long ownerId;

    /** 创建人ID */
    private Long creatorId;

    /** 参与人ID(逗号分隔) */
    private String participantIds;

    /** 抄送人ID(逗号分隔) */
    private String ccIds;

    /** 监控人ID(逗号分隔)， 新增；权限与选人逻辑以后定义 */
    private String monitorIds;

    /** 分配方式 single/multi/role/claim */
    private String assigneeType;

    /** 所属部门ID */
    private Long deptId;

    /** 所属项目ID(主归属，单值) */
    private Long projectId;

    /** 相关项目ID(逗号分隔)， 新增；区别于 projectId 主归属 */
    private String projectIds;

    /** 相关OKR目标ID(逗号分隔)， 新增 */
    private String goalIds;

    /** 所属模块/分类ID */
    private Long moduleId;

    /** 计划开始 */
    private LocalDateTime planStart;

    /** 计划截止 */
    private LocalDateTime planEnd;

    /** 实际开始 */
    private LocalDateTime actualStart;

    /** 实际完成 */
    private LocalDateTime actualEnd;

    /** 截止日期 */
    private LocalDateTime dueDate;

    /** 完成时间 */
    private LocalDateTime completeTime;

    /** 预计工时 */
    private Integer estHours;

    /** 实际工时 */
    private Integer actualHours;

    /** 故事点（项目任务表单并入任务中心后保留的字段）20261206-chenweihua */
    private BigDecimal storyPoints;

    /** 权重 */
    private Integer weight;

    /** 进度 0-100 */
    private Integer progress;

    /** 风险等级 0无/1低/2中/3高 */
    private Integer riskLevel;

    /** 验收标准 */
    private String acceptanceCriteria;

    /** 标签(逗号分隔) */
    private String tags;

    /** 自定义字段值（P2-01，key=field_key，jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String customFields;

    /** 所属任务集（P2-06） */
    private Long setId;

    // === ：外部任务同步字段（CRM / PM → 任务中心总表） ===
    /** 任务来源：COLLAB(原生)/CRM(客户管理)/PM(项目管理)；null 表示原生任务 */
    private String source;

    /** 来源系统任务原始 ID（fe_crm_task.id；项目任务与总表同 id） */
    private Long sourceId;

    /** 关联业务类型：customer/lead/opportunity/order/contract/project */
    private String bizType;

    /** 关联业务 ID（客户 ID / 项目 ID 等） */
    private Long bizId;

    /** 关联业务名称（客户名 / 项目名，冗余展示） */
    private String bizName;

    /** 来源系统原始状态字符串 */
    private String sourceStatus;

    /** 回跳来源任务的地址 */
    private String sourceUrl;

    /** 关注人ID */
    private String watchers;

    /** 阅读标志 0未读/1已读 */
    private Integer readFlag;

    /** 排序号 */
    private Integer sortOrder;

    /** 乐观锁版本 */
    private Integer version;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private Long createBy;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT_UPDATE)
    private Long updateBy;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 软删 0存在/1删除 */
    @TableLogic
    private Integer delFlag;

    /** 软删操作人（回收站展示，B-P1-03 增量列） */
    private Long deleteBy;

    /** 软删时间（回收站展示，B-P1-03 增量列） */
    private LocalDateTime deleteTime;
}