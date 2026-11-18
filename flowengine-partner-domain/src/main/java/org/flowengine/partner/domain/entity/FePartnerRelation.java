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
 * 伙伴间关系（契约 01 卷资源 relation，表 fe_partner_relation）。
 * 20261115-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 *
 * <p>纯 POJO；对外字段以附录 A.10 为准
 * （id/partnerId/relatedPartnerId/relatedName/relationType/desc）。
 * desc 近保留字，落库列名 relation_desc，Converter 映射；remark 与审计列不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerRelation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 主体伙伴 fe_partner.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 关联伙伴 fe_partner.id（可为空：关联外部未建档主体） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long relatedPartnerId;

    /** 关联伙伴名称（冗余展示） */
    private String relatedName;

    /** partner_relation_type 枚举：equity / parent_child / same_legal / other */
    private String relationType;

    /** 关系描述（契约字段 desc，落库列 relation_desc） */
    private String desc;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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
