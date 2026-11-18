package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 培训记录快照（契约 05 卷 §5.1 桥接 training / 附录 A.30，真源 demo/business.ts Training）。
 * 20261116-chenweihua：owner 档；date 对外字段映射 training_date 列；
 * 与专项培训计划 FePartnerTrainingPlan 是两套形状，不复用。
 */
@Data
@Accessors(chain = true)
public class FePartnerTraining implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴名称文本 */
    private String partner;

    /** 课程名称文本 */
    private String course;

    /** 考试得分 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal score;

    /** 是否已认证 */
    private Boolean certified;

    /** 培训日期 yyyy-MM-dd（demo 字段 date） */
    private String date;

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