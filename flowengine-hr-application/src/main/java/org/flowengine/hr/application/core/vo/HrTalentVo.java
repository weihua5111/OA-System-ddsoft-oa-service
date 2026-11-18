package org.flowengine.hr.application.core.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 人才出参（契约 HrTalent，types/api/hr/core.ts L185-194）。
 * 20261117-chenweihua B4-T4：follows 跟进时间线聚合装配（hr_talent_follow 子表）——
 * talent.vue 列表「跟进数」r.follows.length 与详情时间线消费，缺则页面坏；
 * follows 元素复用 HrTalentFollow 实体（time/text/by 契约别名已由契约修复轮 @JsonProperty 覆盖）；
 * 空跟进恒出空数组不出 null；tags JSON 整块出参；revision/remark 保留（照 HrBlacklistVo 先例）。
 */
@Data
public class HrTalentVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String name;
    private String source;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String tags;
    private String performance;
    private String potential;
    private String remark;
    private Integer revision;
    private List<HrTalentFollow> follows;

    public static HrTalentVo from(HrTalent e, List<HrTalentFollow> follows) {
        HrTalentVo vo = new HrTalentVo();
        vo.setId(e.getId());
        vo.setName(e.getName());
        vo.setSource(e.getSource());
        vo.setUserId(e.getUserId());
        vo.setTags(e.getTags());
        vo.setPerformance(e.getPerformance());
        vo.setPotential(e.getPotential());
        vo.setRemark(e.getRemark());
        vo.setRevision(e.getRevision());
        vo.setFollows(follows == null ? List.of() : follows);
        return vo;
    }
}