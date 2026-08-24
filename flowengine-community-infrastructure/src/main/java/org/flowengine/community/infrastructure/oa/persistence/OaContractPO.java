package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA合同PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_contract")
@KeySequence("seq_fe_oa_contract")
public class OaContractPO extends OaBasePO {

    @TableField("contract_no")
    private String contractNo;

    @TableField("contract_name")
    private String contractName;

    @TableField("contract_type")
    private String contractType;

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

    @TableField("status")
    private String status;

    @TableField("attachment_urls")
    private String attachmentUrls;

    @TableField("responsible_persons")
    private String responsiblePersons;

    @TableField("members")
    private String members;

    @TableField("copy_persons")
    private String copyPersons;
}
