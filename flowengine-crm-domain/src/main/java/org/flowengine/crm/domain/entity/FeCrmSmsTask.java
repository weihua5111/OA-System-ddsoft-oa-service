package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 短信群发。
 * 20261026-chenweihua：群发是一次「对一批人发一条内容」的动作，
 * 目标名单、发送内容、审核结论都要留痕 —— 事后客户投诉「没收到 / 发了什么」时，
 * 没有这份快照就只剩一句口头的「我发过」。
 *
 * <p><b>target_ids 用 List&lt;String&gt; 承接</b>：库里是 jsonb 数组（契约 §2.1），
 * 前端按 string[] 解析；用裸字符串承接会让前端每次都要自己 split，出错无提示。
 *
 * <p><b>计数与状态不由前端决定</b>：目标数、已发送数、到达数、审核结论都是服务端算出来的，
 * 前端传什么落什么的话，发送成功率就成了手工填的数字。
 *
 * <p>本实体是纯 JavaBean，不带任何表映射注解（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmSmsTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 任务编号，留空时由服务端按雪花 id 生成 */
    private String taskNo;

    /** 任务名称 */
    private String taskName;

    /** 发送内容 */
    private String content;

    /**
     * 引用的短信模板 id（BP-07）。
     *
     * <p>20261102-chenweihua：原型《新建群发》有「从短信模板库选择」入口，
     * 《群发详情》也有「短信模板」这一行 —— 不记 template_id 就只能把模板内容抄进正文，
     * 抄完之后「这单用的是哪个模板」就再也查不出来了。
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId;

    /** 目标类型：customer 按客户 / contact 按联系人（契约不设白名单，原样入库） */
    private String targetType;

    /** 目标名单 id 列表（jsonb 数组） */
    private List<String> targetIds = new ArrayList<>();

    /** 目标数量：由服务端按名单长度算，不采信前端传值 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer targetCount;

    /** 状态：draft / pending_audit / audit_failed / pending_send / sent，见 MassSendStatusEnum */
    private String status;

    /** 审核人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long auditUserId;

    /** 审核人姓名 */
    private String auditUserName;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核备注：驳回时必填，是发起人唯一能看到的驳回原因 */
    private String auditRemark;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 已发送数：发送链路回填的计数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer sentCount;

    /** 到达数：发送链路回填的计数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer arriveCount;

    /** 创建人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long creatorId;

    /** 创建人姓名 */
    private String creatorName;

    /** 创建部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 备注 */
    private String remark;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
