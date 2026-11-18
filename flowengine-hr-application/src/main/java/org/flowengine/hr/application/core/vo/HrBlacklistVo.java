package org.flowengine.hr.application.core.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.core.entity.HrBlacklist;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.format.DateTimeFormatter;

/**
 * 黑名单出参（契约 HrBlacklist，types/api/hr/core.ts L196-204）。
 * 20261117-chenweihua B4-T4：照 B2/B3 VO 先例回填 createBy/createTime 审计公共列（实体 @JsonIgnore）——
 * blacklist.vue 列表「录入人/时间」列直接消费 createBy/createTime，缺则空列；
 * attachments JSON 整块出参；revision/remark 保留。Controller 边界只读投影。
 */
@Data
public class HrBlacklistVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String name;
    private String phone;
    private String reason;
    private String createBy;
    private String createTime;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String attachments;
    private Integer revision;
    private String remark;

    public static HrBlacklistVo from(HrBlacklist e) {
        HrBlacklistVo vo = new HrBlacklistVo();
        vo.setId(e.getId());
        vo.setName(e.getName());
        vo.setPhone(e.getPhone());
        vo.setReason(e.getReason());
        vo.setCreateBy(e.getCreateBy());
        vo.setCreateTime(e.getCreateTime() == null ? null : e.getCreateTime().format(DATETIME));
        vo.setAttachments(e.getAttachments());
        vo.setRevision(e.getRevision());
        vo.setRemark(e.getRemark());
        return vo;
    }
}