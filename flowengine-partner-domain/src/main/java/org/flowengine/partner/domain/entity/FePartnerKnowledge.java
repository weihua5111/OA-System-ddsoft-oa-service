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
 * 知识库条目（契约 05 卷 §5.4 专项族 service，表 fe_partner_knowledge）。
 * 20261116-chenweihua：只读投影——契约无 knowledge create 端点，与 03 卷 terminalStore
 * 只读桥接同口径：不补业务种子、不扩契约加 CRUD（§5.13）。
 *
 * <p>纯 POJO；对外字段以附录 A.100.11 为准（id/code/title/category/summary/updatedAt）。
 * updatedAt 是日期粒度 yyyy-MM-dd（demo 种子即日期），String 承接，PO date 列。
 *
 * <p><b>派生字段不落库</b>：usageCount（被工单引用次数，来自工单 kb_ids 实时聚合，
 * 不是人工计数）/hot（usageCount ≥ KB_HOT_USAGE=3，高频条目应优先复核维护），
 * 服务层填充（demo kbUsage / PvTicketKb.vue 同口径）。
 */
@Data
@Accessors(chain = true)
public class FePartnerKnowledge implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 条目编号（如 KB-001，重复引用文案点名） */
    private String code;

    /** 条目标题 */
    private String title;

    /** service_ticket_category 枚举：与工单分类同字典 */
    private String category;

    /** 标准解法摘要 */
    private String summary;

    /** 条目维护日期 yyyy-MM-dd */
    private String updatedAt;

    // ==================== 派生字段（服务层填充，不落库） ====================

    /** 被工单引用次数（工单 kb_ids 实时聚合） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer usageCount;

    /** 高频条目（usageCount ≥ 3，应优先复核维护） */
    private Boolean hot;

    /** 乐观锁版本号 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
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