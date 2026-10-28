package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 工单。
 * 20261026-chenweihua：工单是「待处理 → 已完结 / 被退回」的一次性处理单据，
 * 与可无限次流转的流程引擎实例不是一回事，因此这里只保留一张扁平的工单表，
 * 处理轨迹靠状态 + 处理结果字段承载，不另建轨迹表。
 *
 * <p>customer_name / contact_name 冗余落库：工单列表要展示客户与联系人，
 * 每次列表回查两张关联表就是 N+1，工单量一大列表页直接拖垮数据库。
 *
 * <p>本实体是纯 POJO，不带任何 MyBatis 注解；表映射在 infrastructure 侧的 PO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmWorkOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花 ID 超过 JS 安全整数，必须以字符串出参，否则前端按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工单编号 */
    private String orderNo;

    /** 工单标题 */
    private String title;

    /** normal 普通工单 / after_sale 售后工单 / repair 维修工单 */
    private String orderType;

    private Long customerId;

    /** 冗余客户名，列表直接读，避免回查 */
    private String customerName;

    private Long contactId;

    private String contactName;

    /** pending 待处理 / returned 被退回 / finished 已完结 */
    private String status;

    /** low 低 / normal 普通 / high 高 / urgent 紧急 */
    private String priority;

    /** 工单内容 */
    private String content;

    /** 处理结果，完结时回填 */
    private String processResult;

    private Long handlerId;

    private String handlerName;

    private Long creatorId;

    private String creatorName;

    private Long deptId;

    /** 完结时间，完结时回填 */
    private LocalDateTime finishTime;

    private String remark;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
