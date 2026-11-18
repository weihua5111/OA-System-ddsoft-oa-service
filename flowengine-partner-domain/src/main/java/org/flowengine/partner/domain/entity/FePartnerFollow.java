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
 * 伙伴跟进记录（契约 01 卷资源 follow，表 fe_partner_follow）。
 * 20261115-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 *
 * <p>纯 POJO；对外字段以附录 A.7 为准
 * （id/partnerId/followType/content/nextPlan/nextTime/followerName/createTime）。
 * createTime 是业务字段「跟进时间」，映射 create_time 列（yyyy-MM-dd HH:mm:ss）；
 * remark 与其余审计列不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerFollow implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属伙伴 fe_partner.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** partner_follow_type 枚举：phone / visit / online / meeting / other */
    private String followType;

    /** 跟进内容（必填） */
    private String content;

    /** 下一步计划 */
    private String nextPlan;

    /** 下次跟进时间，yyyy-MM-dd HH:mm:ss */
    private String nextTime;

    /** 跟进人姓名 */
    private String followerName;

    /** 跟进时间（契约 createTime 字段映射 create_time 列），yyyy-MM-dd HH:mm:ss */
    private String createTime;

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
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}