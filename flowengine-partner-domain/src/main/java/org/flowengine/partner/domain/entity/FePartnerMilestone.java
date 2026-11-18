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
 * 商机里程碑（契约 05 卷 §5.2 opportunity 族子资源 / 附录 A.100.9，真源 demo/opportunity.ts Milestone）。
 * 20261116-chenweihua：归属借父商机推导，无 ownerId/deptId 列；
 * 与 02 卷交付里程碑是两套形状，不复用。日期对外 yyyy-MM-dd 文本。
 */
@Data
@Accessors(chain = true)
public class FePartnerMilestone implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属商机 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long oppId;

    /** 里程碑名称 */
    private String name;

    /** 里程碑负责人姓名文本 */
    private String owner;

    /** 截止日期 yyyy-MM-dd */
    private String dueAt;

    /** pending 待完成 / done 已完成 */
    private String status;

    /** 完成日期 yyyy-MM-dd（complete 动作回写） */
    private String doneAt;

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
