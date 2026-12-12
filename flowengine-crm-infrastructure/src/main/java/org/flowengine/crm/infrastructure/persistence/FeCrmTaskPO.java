package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.time.LocalDateTime;

/**
 * CRM 任务持久化对象（20261206-chenweihua：表从 fe_crm_task 换成 collab_task）。
 *
 * <p>CRM 任务与任务中心、项目任务共用 collab_task 一行（id 相同），因此这里有两类列要维护：
 * <ul>
 *   <li>CRM 列：crm_ 扩展列（状态文案 / 紧要程度 / 结果 / 备注 / 姓名冗余 / 参与人 / 提醒 / 附件 / 删除标记）
 *       与总表同名同义的列（title / description / type / biz_* / plan_start / plan_end / complete_time 等）；</li>
 *   <li>投影列：status / priority / source / source_status / del_flag 等，由仓储层按 CRM 值派生写入，
 *       使任务中心的列表、看板、详情与 CRM 页始终一致。</li>
 * </ul>
 * 规范 §1.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName(value = "collab_task", autoResultMap = true)
public class FeCrmTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务编号（总表 task_no） */
    @TableField("task_no")
    private String taskNo;

    private String title;

    /** CRM 任务类型 normal/followup（总表 type 是工作项类型，不能混用） */
    @TableField("crm_task_type")
    private String taskType;

    @TableField("biz_type")
    private String bizType;

    @TableField("biz_id")
    private Long bizId;

    @TableField("biz_name")
    private String bizName;

    /** 关联项目（20261206-chenweihua：双向绑定，项目页按 project_id 取数） */
    @TableField("project_id")
    private Long projectId;

    /** CRM 状态文案（总表 status 为九态整型投影，不能混用） */
    @TableField("crm_status")
    private String status;

    /** 开始时间（总表 plan_start） */
    @TableField("plan_start")
    private LocalDateTime startTime;

    /** 截止时间（总表 plan_end / due_date 同步投影） */
    @TableField("plan_end")
    private LocalDateTime deadline;

    /** 完成时间（总表 complete_time） */
    @TableField("complete_time")
    private LocalDateTime finishTime;

    /** 任务内容（总表 description） */
    @TableField("description")
    private String content;

    /** 任务结果（CRM 专有） */
    @TableField("crm_result")
    private String result;

    @TableField("creator_id")
    private Long creatorId;

    @TableField("crm_creator_name")
    private String creatorName;

    @TableField("owner_id")
    private Long ownerId;

    @TableField("crm_owner_name")
    private String ownerName;

    @TableField("dept_id")
    private Long deptId;

    @TableField("crm_remark")
    private String remark;

    /** 紧要程度（原型文案）：重要 / 普通 / 重要且紧急 */
    @TableField("crm_priority")
    private String priority;

    /**
     * 参与人员 jsonb 列 [{userId,name}]。
     * jsonb 列必须标注 JsonbTypeHandler（同 attachments，varchar 参数会被 PostgreSQL 拒绝）。
     */
    @TableField(value = "crm_participants", typeHandler = JsonbTypeHandler.class)
    private String participants;

    /** 任务提醒时机（原型文案）：准时 / 提前 / 延后 */
    @TableField("crm_remind_type")
    private String remindType;

    /** 提醒方式（原型文案）：系统消息 / 邮件通知 / 短信通知 */
    @TableField("crm_remind_way")
    private String remindWay;

    /** 相关附件 jsonb 列（CRM 专有：任务中心统一附件表不放 CRM 附件） */
    @TableField(value = "crm_attachments", typeHandler = JsonbTypeHandler.class)
    private String attachments;

    /** CRM 逻辑删除标记 char(1)：总表 del_flag 同步投影 */
    @TableField("crm_del_flag")
    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // ===================== 总表投影列（仅仓储层写库用） =====================

    /** 总表九态状态码（由 CRM 状态派生） */
    @TableField("status")
    private Integer collabStatus;

    /** 总表优先级 1低/2中/3高/4紧急（由紧要程度派生） */
    @TableField("priority")
    private Integer collabPriority;

    /** 总表分类，CRM 任务固定 CRM */
    @TableField("category")
    private String collabCategory;

    /** 总表工作项类型，CRM 任务固定 task（CRM 自己的 normal/followup 落在 crm_task_type） */
    @TableField("type")
    private String collabType;

    /** 总表来源标记，CRM 任务固定 CRM */
    @TableField("source")
    private String collabSource;

    /** 来源原始 ID（= id，任务本体不再是副本） */
    @TableField("source_id")
    private Long collabSourceId;

    /** 来源原始状态（任务中心展示用） */
    @TableField("source_status")
    private String collabSourceStatus;

    /** 回跳 CRM 详情的地址 */
    @TableField("source_url")
    private String collabSourceUrl;

    /** 总表逻辑删除（0存在 1删除） */
    @TableField("del_flag")
    private Integer collabDelFlag;

    /** 参与人员 CSV 投影（任务中心展示沿用 jsonb 文本，与旧副本口径一致） */
    @TableField("participant_ids")
    private String participantIds;
}
