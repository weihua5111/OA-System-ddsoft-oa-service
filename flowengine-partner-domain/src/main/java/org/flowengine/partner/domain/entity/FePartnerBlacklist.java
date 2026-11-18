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
 * 伙伴黑名单/灰名单（契约 01 卷资源 blacklist，表 fe_partner_blacklist）。
 * 20261115-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 *
 * <p>纯 POJO；对外字段以附录 A.5 为准
 * （id/partnerId/partnerName/type/reason/effectiveDate/status/scope/releaseReason/releaseBy）。
 * release_time / process_inst_id 是内部留痕列，不进对外 DTO。
 *
 * <p>列入 → 主档 blacklisted + 流水（原因码 blacklist）；
 * 解禁 → 本记录 released + 主档 blacklisted→frozen（不直接回 qualified，需重新准入）。
 * 同一伙伴至多一条 active 记录（部分唯一索引兜底，服务层先查重翻译中文文案）。
 */
@Data
@Accessors(chain = true)
public class FePartnerBlacklist implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属伙伴 fe_partner.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 伙伴名称（冗余展示） */
    private String partnerName;

    /** blacklist_type 枚举：black / gray */
    private String type;

    /** 列入原因（必填） */
    private String reason;

    /** 生效日期 yyyy-MM-dd */
    private String effectiveDate;

    /** blacklist_status 枚举：active / released */
    private String status;

    /** 生效范围：group 集团 / company 本公司 */
    private String scope;

    /** 解禁原因（解禁必填） */
    private String releaseReason;

    /** 解禁操作人姓名 */
    private String releaseBy;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 解禁时间（内部留痕列） */
    @JsonIgnore
    private LocalDateTime releaseTime;

    /** 审批流程实例 id 预留（决策 D1：只预留不实现） */
    @JsonIgnore
    private String processInstId;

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