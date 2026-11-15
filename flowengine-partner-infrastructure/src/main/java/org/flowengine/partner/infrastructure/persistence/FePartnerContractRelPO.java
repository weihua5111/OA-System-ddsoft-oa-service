package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 伙伴合同/客户关联持久化对象（fe_partner_contract_rel）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * amount numeric(18,2) 万元；sign_date/expire_date date 列用 LocalDate；remark 列不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_contract_rel")
public class FePartnerContractRelPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String contractNo;

    private String contractName;

    private String contractType;

    private BigDecimal amount;

    private LocalDate signDate;

    private LocalDate expireDate;

    private String status;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
