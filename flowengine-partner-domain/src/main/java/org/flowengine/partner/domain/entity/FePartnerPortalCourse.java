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
 * 门户课程目录（契约 05 卷 §5.6 专项族 portal，表 fe_partner_portal_course）。
 * 20261116-chenweihua：只读 catalog——全局静态课程目录（无伙伴归属），6 门课种子逐字搬 demo courseSeed。
 *
 * <p>纯 POJO；对外字段以附录 A.100.14 为准（id/code/title/category/hours/required）。
 * category 是 demo 中文标签（产品/销售/实施/合规）直接落库；required 必修标记供金牌门禁统计。
 * 合规课 CMP-401 按 code 识别（不硬编码 id）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPortalCourse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 课程编号（PRD-101 等；合规课 CMP-401） */
    private String code;

    /** 课程标题 */
    private String title;

    /** 课程分类：产品/销售/实施/合规 */
    private String category;

    /** 课时 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer hours;

    /** 是否必修 */
    private Boolean required;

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
