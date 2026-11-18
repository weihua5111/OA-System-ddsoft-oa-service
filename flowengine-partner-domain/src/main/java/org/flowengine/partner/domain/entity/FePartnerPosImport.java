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
 * POS 导入记录（契约 04 卷通用资源 posImport / 附录 A.54，真源 demo/incentive.ts PosImport）。
 * 20261116-chenweihua：owner 档独立归属；import 动作真解析 CSV 并回写统计。
 */
@Data
@Accessors(chain = true)
public class FePartnerPosImport implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 期间 yyyy-MM */
    private String period;

    private String fileName;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer totalRows;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer successRows;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer errorRows;

    /** partner_pos_import_status：pending / parsed / failed */
    private String status;

    /** 导入时间 yyyy-MM-dd */
    private String importTime;

    /** 解析说明 */
    private String parseNote;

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
