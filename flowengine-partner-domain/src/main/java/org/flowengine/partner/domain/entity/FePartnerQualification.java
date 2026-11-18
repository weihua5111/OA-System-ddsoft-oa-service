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
 * 伙伴资质证照（契约 01 卷资源 qualification，表 fe_partner_qualification）。
 * 20261115-chenweihua：owner 档子资源 —— 本表无 owner_id/dept_id 列，归属借父伙伴 fe_partner 推导。
 *
 * <p>纯 POJO；对外字段以附录 A.3 为准
 * （id/partnerId/qualType/qualName/certNo/issueOrg/issueDate/expireDate/status/fileName），
 * 日期 yyyy-MM-dd 用 String 承接，remark 与审计列不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerQualification implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 资质类型（营业执照 / ISO9001 / 行业许可等） */
    private String qualType;

    /** 证照名称 */
    private String qualName;

    /** 证书编号 */
    private String certNo;

    /** 发证机构 */
    private String issueOrg;

    /** 发证日期 yyyy-MM-dd */
    private String issueDate;

    /** 到期日期 yyyy-MM-dd（30/15/7 天梯度预警依据） */
    private String expireDate;

    /** qualification_status 枚举：valid / expiring / expired / revoked */
    private String status;

    /** 附件文件名（文件实体走 fe_file 域） */
    private String fileName;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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
