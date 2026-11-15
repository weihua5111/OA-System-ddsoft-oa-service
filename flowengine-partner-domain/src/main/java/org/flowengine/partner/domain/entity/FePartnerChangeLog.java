package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 伙伴变更流水（契约 01 卷资源 changelog，表 fe_partner_change_log）。
 * 20261115-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 *
 * <p><b>只写不改</b>（契约 01 卷 §1.6）：任何人不得 UPDATE/DELETE，
 * 因此 version 不对外暴露（无修改路径），仓储端口也不提供 update/delete。
 *
 * <p>纯 POJO；对外字段以附录 A.8 为准
 * （id/partnerId/changeType/fieldName/oldValue/newValue/operator/createTime）。
 * createTime 是业务字段「变更时间」，映射 create_time 列；reason_code 是内部列（N10 原因码），不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerChangeLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属伙伴 fe_partner.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 变更类型：status 状态流转 / merge 合并 / sensitive 敏感变更 / field 字段修改等 */
    private String changeType;

    /** 变更字段名 */
    private String fieldName;

    /** 旧值（长文本/JSON） */
    private String oldValue;

    /** 新值 */
    private String newValue;

    /** 操作人姓名（展示用；登录账号在 create_by） */
    private String operator;

    /** 变更时间（契约 createTime 字段映射 create_time 列），yyyy-MM-dd HH:mm:ss */
    private String createTime;

    /** 内部乐观锁列：只写不改，无对外修改路径，不暴露 */
    @JsonIgnore
    private Integer version;

    /** 状态流转原因码（N10），内部列不暴露 */
    @JsonIgnore
    private String reasonCode;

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