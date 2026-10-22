package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同台账 PO（映射基线表 fe_oa_contract，一期规范实现，不改动存量半残合同链）
 *
 * <p>主键 id 由数据库序列 seq_fe_oa_contract 生成，使用 INPUT 策略，insert 不主动赋值。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_oa_contract")
public class ContractMgtPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    @TableField("contract_no")
    private String contractNo;

    @TableField("contract_name")
    private String contractName;

    /** 1 正式合同 / 2 临时合同 / 3 编外合同（一期前端写死字典） */
    @TableField("contract_type")
    private String contractType;

    /** 1 一次性 / 2 分期 / 3 月结（一期前端写死） */
    @TableField("payment_type")
    private String paymentType;

    @TableField("party_a")
    private String partyA;

    @TableField("party_b")
    private String partyB;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("sign_date")
    private LocalDateTime signDate;

    @TableField("start_date")
    private LocalDateTime startDate;

    @TableField("end_date")
    private LocalDateTime endDate;

    /** draft/pending/signed/performing/expired/terminated/voided */
    @TableField("status")
    private String status;

    @TableField("remark")
    private String remark;

    @TableField("attachment_urls")
    private String attachmentUrls;

    @TableField("responsible_persons")
    private String responsiblePersons;

    @TableField("members")
    private String members;

    @TableField("copy_persons")
    private String copyPersons;

    // ===== 一期增量字段（见增量 SQL 脚本） =====

    /** 己方主体 */
    @TableField("our_party")
    private String ourParty;

    @TableField("counterparty_contact")
    private String counterpartyContact;

    @TableField("counterparty_phone")
    private String counterpartyPhone;

    @TableField("currency")
    private String currency;

    /** 付款条件/账期，文字描述 */
    @TableField("payment_terms")
    private String paymentTerms;

    @TableField("deposit_amount")
    private BigDecimal depositAmount;

    /** 质保期（月） */
    @TableField("warranty_months")
    private Integer warrantyMonths;

    /** none/applied/sealed 用印状态 */
    @TableField("seal_status")
    private String sealStatus;

    /** low/mid/high，一期仅记录不拦截 */
    @TableField("risk_level")
    private String riskLevel;

    /** unfiled/filed 归档状态 */
    @TableField("archive_status")
    private String archiveStatus;

    @TableField("create_by")
    private String createBy;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_by")
    private String updateBy;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("del_flag")
    private String delFlag;
}
