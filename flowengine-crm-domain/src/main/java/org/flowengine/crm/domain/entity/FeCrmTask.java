package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.common.JsonbTextSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 任务。
 * 任务是「我要在某个时间前做完一件事」的待办，
 * 与工单（别人交给我的单据）最大的差别是任务有明确的 owner 和截止时间，
 * 因此任务列表按 owner 收敛，任务状态机也比工单多一个 doing 中间态。
 *
 * <p>biz_type / biz_id / biz_name 是「挂在哪个业务对象上」的三元组冗余：
 * 任务列表要显示关联的单据名称，冗余一份比每次回查业务表便宜得多。
 *
 * <p>本实体是纯 POJO，不带任何 MyBatis 注解；表映射在 infrastructure 侧的 PO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花 ID 超过 JS 安全整数，必须以字符串出参 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 任务编号 */
    private String taskNo;

    /** 任务标题 */
    private String title;

    /** normal 普通任务 / followup 跟进任务 */
    private String taskType;

    /** 关联业务类型：customer / opportunity / order 等 */
    private String bizType;

    private Long bizId;

    /** 冗余业务名称，列表直接读 */
    private String bizName;

    /**
     * 关联项目 ID（20261206-chenweihua）：任务与项目是「关联即绑定」关系，
     * 绑定后项目页任务列表按 project_id 能直接看到这条 CRM 任务。
     */
    private Long projectId;

    /** not_started 未开始 / doing 进行中 / cancelled 已取消 / timeout 已超时 / finished 已完成 / unfinished 未完成 */
    private String status;

    private LocalDateTime startTime;

    /** 截止时间，任务列表按它排期 */
    private LocalDateTime deadline;

    /** 完成时间，完结时回填 */
    private LocalDateTime finishTime;

    private String content;

    /** 任务结果，完结时回填 */
    private String result;

    private Long creatorId;

    private String creatorName;

    /** 任务负责人，列表按它收敛 */
    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String remark;

    /**
     * 紧要程度（原型文案）：重要 / 普通 / 重要且紧急。
     * 四字段（priority/participants/remindType/remindWay）只存储与展示，不做定时推送。
     */
    private String priority;

    /**
     * 参与人员，jsonb 文本 [{userId,name}]，与客户协作人 team 同形状。
     * 出参用 JsonbTextSerializer 还原成数组，前端零解析直接渲染（同 attachments 口径）。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String participants;

    /** 任务提醒时机（原型文案）：准时 / 提前 / 延后 */
    private String remindType;

    /** 提醒方式（原型文案）：系统消息 / 邮件通知 / 短信通知 */
    private String remindWay;

    /**
     * 相关附件，jsonb 文本：[{id,name,url,size,uploaderId,uploaderName,uploadTime}]。
     * 出参用 JsonbTextSerializer 还原成数组，前端零解析直接渲染表格；
     * 文件本体走统一附件上传（crm 目录），这里只存元数据与访问地址。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String attachments;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
