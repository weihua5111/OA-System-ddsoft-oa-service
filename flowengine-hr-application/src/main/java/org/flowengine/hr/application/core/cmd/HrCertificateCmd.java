package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 证照新增/修改入参（前端 HrCertificate，core.ts）。
 * 20261117-chenweihua：attachments 是 JSON 整块 text String 透传；
 * expireDate 空串表示清空（长期有效）；userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrCertificateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 证照类型（学历/学位/职业资格等，必填） */
    private String type;

    /** 证书编号 */
    private String certNo;

    /** 发证机构 */
    private String issuer;

    /** 发证日期 yyyy-MM-dd */
    private String issueDate;

    /** 到期日期 yyyy-MM-dd（到期提醒依据，长期有效为空） */
    private String expireDate;

    /** 附件 JSON 文本 [{name, url}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}