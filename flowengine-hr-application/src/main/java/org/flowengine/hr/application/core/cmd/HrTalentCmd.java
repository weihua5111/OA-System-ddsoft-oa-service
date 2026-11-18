package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 人才新增/修改入参（前端 HrTalent，core.ts）。
 * 20261117-chenweihua：tags 是 JSON 整块 text String 透传；follows 在 hr_talent_follow 子表，
 * 不在本 Cmd（B0 无跟进写端点）；source/userId 是身份字段创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrTalentCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 人才姓名（必填） */
    private String name;

    /** 来源：internal 内部员工 / candidate 外部候选人（缺省 candidate，不可修改） */
    private String source;

    /** 内部员工 sys_user.user_id（外部候选人为空；不可修改） */
    private Long userId;

    /** 标签数组 JSON 文本，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String tags;

    /** 绩效评级（如 A/B/C，可空） */
    private String performance;

    /** 潜力评级（如 高/中/低，可空） */
    private String potential;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}