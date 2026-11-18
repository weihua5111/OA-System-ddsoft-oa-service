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
 * 伙伴标签（契约 01 卷资源 tag，表 fe_partner_tag）。
 * 20261115-chenweihua：自定义标签 + 多标签分群，name 未删除内唯一。
 *
 * <p><b>company 档</b>：公司级基础字典，跨部门共享，豁免 owner 收敛（契约 01 卷 §1.1/§1.6）。
 *
 * <p>纯 POJO；对外字段以附录 A.12 为准（id/name/color），remark 与审计列不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerTag implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 标签名（未删除内唯一） */
    private String name;

    /** 标签颜色（前端展示色值） */
    private String color;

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