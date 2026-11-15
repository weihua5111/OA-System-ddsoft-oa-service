package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴资质证照新增/修改入参（契约 01 卷资源 qualification，附录 A.3）。
 * 20261115-chenweihua：字段以附录 A 为准；version 修改必带。remark 不在对外形状，不收。
 * 修改时 partnerId 不可变更（资质不允许跨伙伴迁移），服务层以存量记录的 partnerId 为准。
 */
@Data
public class PartnerQualificationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属伙伴 id（新建必带） */
    private Long partnerId;

    private String qualType;

    private String qualName;

    private String certNo;

    private String issueOrg;

    /** 发证日期 yyyy-MM-dd */
    private String issueDate;

    /** 到期日期 yyyy-MM-dd */
    private String expireDate;

    /** qualification_status 枚举：valid / expiring / expired / revoked */
    private String status;

    private String fileName;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
