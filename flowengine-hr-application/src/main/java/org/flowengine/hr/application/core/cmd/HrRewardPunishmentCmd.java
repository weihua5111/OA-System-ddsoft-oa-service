package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 奖惩单新增/修改入参（前端 HrRewardPunishment，core.ts）。
 * 20261117-chenweihua：attachments 是 JSON 整块 text String 透传；
 * 单据审批字段由服务端维护（创建置 draft）；userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrRewardPunishmentCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 奖惩类别：reward 奖励 / punishment 惩处（必填） */
    private String kind;

    /** 奖惩细类（嘉奖/记功/警告/记过等） */
    private String category;

    /** 奖惩金额（元，惩处可为 0） */
    private BigDecimal amount;

    /** 奖惩等级 */
    private String level;

    /** 奖惩事由 */
    private String reason;

    /** 生效日期 yyyy-MM-dd */
    private String effectDate;

    /** 附件 JSON 文本 [{name, url}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}