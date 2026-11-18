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
 * 赢单/丢单复盘（契约 05 卷 §5.2 opportunity 族子资源 / 附录 A.100.9，真源 demo/opportunity.ts WinReview）。
 * 20261116-chenweihua：close 同步生成、review 补录，一个商机一条；归属借父商机推导，无 ownerId/deptId 列。
 */
@Data
@Accessors(chain = true)
public class FePartnerWinReview implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属商机 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long oppId;

    /** won 赢单 / lost 丢单 */
    private String result;

    /** 商机预计金额快照（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 赢单/丢单原因 */
    private String reason;

    /** 经验教训 */
    private String lessons;

    /** 复盘人 */
    private String reviewer;

    /** 创建日期 yyyy-MM-dd（业务字段） */
    private String createdAt;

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
