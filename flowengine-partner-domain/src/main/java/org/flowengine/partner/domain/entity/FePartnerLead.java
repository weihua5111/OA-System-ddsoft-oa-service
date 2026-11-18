package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 线索（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，真源 demo/opportunity.ts Lead）。
 * 20261116-chenweihua：owner 档，自有归属列；契约未定义 create 端点，转化走 lead/convert。
 * 日期对外 yyyy-MM-dd 文本。
 */
@Data
@Accessors(chain = true)
public class FePartnerLead implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 线索编号（服务端生成 LD+雪花） */
    private String leadNo;

    /** 公司名称 */
    private String company;

    /** 联系人 */
    private String contact;

    /** 区域 */
    private String region;

    /** 意向产品线 */
    private String intentLine;

    /** 来源：伙伴报备 / 市场活动 / 官网注册 / 转介绍 */
    private String source;

    /** lead_status：new / following / converted / invalid */
    private String status;

    /** 创建日期 yyyy-MM-dd（业务字段） */
    private String createdAt;

    /** 转化后的商机 id（converted 时回写） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long convertedOppId;

    /** 线索备注 */
    private String note;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
