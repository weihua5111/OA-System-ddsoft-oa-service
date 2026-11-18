package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 伙伴合同/客户关联（契约 01 卷资源 contractRel，表 fe_partner_contract_rel）。
 * 20261115-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 *
 * <p><b>合同关联与客户关联共用一个资源</b>（前端 db.contracts 只有一个集合），
 * 靠 contractType 区分（contract / customer），后端不另建客户关联资源。
 *
 * <p>纯 POJO；对外字段以附录 A.9 为准
 * （id/partnerId/contractNo/contractName/contractType/amount/signDate/expireDate/status），
 * amount 单位万元，status 是中文枚举（履行中 / 已到期 / 待签署），remark 与审计列不进对外 DTO。
 */
@Data
@Accessors(chain = true)
public class FePartnerContractRel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 合同编号 */
    private String contractNo;

    /** 合同名称 */
    private String contractName;

    /** 关联类型：contract 合同 / customer 客户关联 */
    private String contractType;

    /** 合同金额，单位万元 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 签署日期 yyyy-MM-dd */
    private String signDate;

    /** 到期日期 yyyy-MM-dd */
    private String expireDate;

    /** 中文枚举（前端逐字）：履行中 / 已到期 / 待签署 */
    private String status;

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
