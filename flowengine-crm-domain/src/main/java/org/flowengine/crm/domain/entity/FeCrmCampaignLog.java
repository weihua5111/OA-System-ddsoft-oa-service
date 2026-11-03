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
 * CRM 营销活动日志。
 *
 * <p>20261030-chenweihua：这是原型《活动详情》里「活动日志」页签的流水 ——
 * 业务人员在活动页上手写一条进展，和系统操作审计不是一回事。
 * 因此单独建表而不复用操作日志：两者读写权限、可删除性、保留期都不同，
 * 合成一张表后「谁能删」就说不清了。
 *
 * <p><b>本实体是纯 JavaBean</b>：不带任何表映射注解，表映射与持久化对象都放在基础设施侧。
 */
@Data
@Accessors(chain = true)
public class FeCrmCampaignLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属活动 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long campaignId;

    /** 日志内容 */
    private String content;

    /** 发布人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long creatorId;

    /** 发布人姓名 */
    private String creatorName;

    /** 归属部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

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
