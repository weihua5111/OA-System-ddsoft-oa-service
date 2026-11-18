package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 离职单新增/修改入参（前端 HrOffboarding，core.ts）。
 * 20261117-chenweihua：handover/attachments 是 JSON 整块 text String 透传；
 * 单据审批字段由服务端维护（创建置 draft）；userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrOffboardingCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 离职类型：主动辞职 / 协商解除 / 辞退 / 退休 / 合同到期不续 */
    private String type;

    /** 最后工作日 yyyy-MM-dd */
    private String lastWorkDate;

    /** 离职原因 */
    private String reason;

    /** 交接清单 JSON 文本 [{item, owner, done}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String handover;

    /** 结算天数 */
    private Integer settlementDays;

    /** 附件 JSON 文本 [{name, url}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}