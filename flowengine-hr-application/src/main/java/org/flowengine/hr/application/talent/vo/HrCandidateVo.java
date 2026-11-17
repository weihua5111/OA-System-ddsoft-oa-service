package org.flowengine.hr.application.talent.vo;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.format.DateTimeFormatter;

/**
 * 候选人出参（契约 HrCandidate，types/api/hr/talent.ts L30-41）。
 * 20261117-chenweihua：B3-T2 审查 Minor-4 承接（照 B2 HrPayrollRunVo 先例）——契约 createTime
 * 落实体公共列（@JsonIgnore），出参必须经本 VO 显式回填，否则前端列表创建时刻为空；
 * createTime 格式化 yyyy-MM-dd HH:mm:ss（契约字符串）；契约无 createBy，不扩字段。
 * 空串↔null 互映射（T1 COMMENT）：talentId 未沉淀 DB null → DTO 空串（字符串出参防精度丢失）；
 * tags JSON 整块文本经 JsonBlockSerializer 原位嵌入（契约 string[]）；resumeUrl 空串原样透传；
 * revision 出参保留（照 B1，前端乐观锁修改必带）；remark 后端备注字段照实体透传口径保留。
 */
@Data
public class HrCandidateVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 主键（字符串出参防前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 候选人姓名（契约 name） */
    private String name;

    /** 手机号（契约 phone） */
    private String phone;

    /** 邮箱（契约 email） */
    private String email;

    /** 来源渠道（契约 channel，种子中文枚举逐字） */
    private String channel;

    /** 标签数组 JSON 文本（契约 tags string[]），整块出参 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    private String tags;

    /** 简历附件地址（契约 resumeUrl，空串=未上传原样透传） */
    private String resumeUrl;

    /** 黑名单命中标记（契约 blacklistHit:boolean，服务端按当前名单计算） */
    private Boolean blacklistHit;

    /** 沉淀人才库 hr_talent.id（契约 talentId 字符串；未沉淀 null → 空串） */
    private String talentId;

    /** 创建时刻 yyyy-MM-dd HH:mm:ss（契约 createTime，公共列显式回填） */
    private String createTime;

    /** 乐观锁版本号（出参保留，照 B1；修改必带） */
    private Integer revision;

    /** 备注 */
    private String remark;

    /** 实体 → VO（只读投影，无副作用） */
    public static HrCandidateVo from(HrCandidate entity) {
        HrCandidateVo vo = new HrCandidateVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setPhone(entity.getPhone());
        vo.setEmail(entity.getEmail());
        vo.setChannel(entity.getChannel());
        vo.setTags(entity.getTags());
        vo.setResumeUrl(entity.getResumeUrl());
        vo.setBlacklistHit(entity.getBlacklistHit());
        vo.setTalentId(entity.getTalentId() == null ? "" : String.valueOf(entity.getTalentId()));
        vo.setCreateTime(entity.getCreateTime() == null ? null : entity.getCreateTime().format(DATETIME));
        vo.setRevision(entity.getRevision());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}
