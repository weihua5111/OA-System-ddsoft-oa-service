package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 短信记录。
 * 20261026-chenweihua：短信记录与通话记录同构，都是「跟某个业务对象的一次触达」，
 * 但分开存是因为触达渠道不同 —— 短信要看接收号码与正文，通话要看时长与录音。
 *
 * <p><b>发送状态只有成功与失败两态</b>（契约 §3.7）：失败率是营销侧的考核口径，
 * 状态用自由文本会出现同义不同字，统计时按枚举取数才准。
 *
 * <p>本实体是纯 JavaBean，不带任何表映射注解（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmSmsRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联业务类型：lead / customer / opportunity / order，见 FollowBizTypeEnum */
    private String bizType;

    /** 关联业务对象 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 关联业务对象名称（冗余落库，不回查关联表） */
    private String bizName;

    /** 接收号码 */
    private String receiverPhone;

    /** 短信正文 */
    private String content;

    /** 发送状态：sent 已发送 / failed 发送失败，见 SmsRecordStatusEnum */
    private String status;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 创建人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long creatorId;

    /** 创建人姓名 */
    private String creatorName;

    /** 归属部门 */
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
