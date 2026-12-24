package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 客户新增/修改入参。
 * HTTP 边界用独立命令对象而非直接绑领域实体 ——
 * 实体带审计列与逻辑删除位，直接暴露等于把 del_flag/tenant_id 交给客户端改。
 *
 * <p><b>followupCount/dealCount/totalAmount/lastFollowupTime 也在命令里但不由客户端决定</b>：
 * 它们是系统维护的聚合值（跟进次数、成交次数、成交额、最后跟进时间），
 * 允许客户端写入等于允许伪造成交额。应用层在新增时强制归零、修改时保持原值。
 */
@Data
public class CustomerCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String customerNo;

    private String customerName;

    private String customerType;

    private String source;

    private Integer level;

    private String status;

    private String industry;

    private String scale;

    private String province;

    private String city;

    private String district;

    private String address;

    private String website;

    private String legalPerson;

    private BigDecimal registerCapital;

    private LocalDate establishDate;

    private String taxNo;

    private String bankName;

    private String bankAccount;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String deptName;

    /** 协作人列表 JSON 文本 [{userId, name}] */
    private String team;

    private Boolean isPublic;

    private Boolean isKey;

    private Boolean protectFlag;

    /**
     * 保护期起始日。
     *
     * <p>：客户端不传时由服务端按「开启保护的那天」补，
     * 传了就以客户端为准（补录历史保护期时需要）。
     */
    private LocalDate protectStartDate;

    private LocalDate protectExpireDate;

    /** 系统维护：跟进次数，客户端入参被忽略 */
    private Integer followupCount;

    /** 系统维护：成交次数，客户端入参被忽略 */
    private Integer dealCount;

    /** 系统维护：成交总额，客户端入参被忽略 */
    private BigDecimal totalAmount;

    /** 系统维护：最后跟进时间，客户端入参被忽略 */
    private LocalDateTime lastFollowupTime;

    /** 下次跟进时间，由业务人员设定 */
    private LocalDateTime nextFollowupTime;

    /**
     * 首要联系人电话（对应 fe_crm_customer.first_contact_phone）。
     * 实体、PO、Converter 与库列都已有该字段，此前命令对象与应用层赋值缺失，
     * 导致经应用服务建档时该字段被静默丢弃——本字段即为补齐该缺口。
     */
    private String firstContactPhone;

    private String remark;
}
