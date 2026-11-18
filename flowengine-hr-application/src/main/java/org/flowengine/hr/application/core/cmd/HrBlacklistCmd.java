package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 黑名单新增/修改入参（前端 HrBlacklist，core.ts）。
 * 20261117-chenweihua：name/reason 必填；attachments 是 JSON 整块 text String 透传；
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrBlacklistCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 姓名（必填） */
    private String name;

    /** 联系电话（查重依据） */
    private String phone;

    /** 列入原因（必填） */
    private String reason;

    /** 附件 JSON 文本 [{name, url}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}