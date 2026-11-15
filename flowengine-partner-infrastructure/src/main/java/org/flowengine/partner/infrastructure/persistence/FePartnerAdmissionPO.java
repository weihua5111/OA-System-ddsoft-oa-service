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
 * 伙伴准入申请持久化对象（fe_partner_admission）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * submit_date 是 date 列；review_time 是 timestamp 列；score numeric(5,2)；
 * form_data / process_inst_id 是内部列（映射但不出对外 DTO）；remark 列不在对外形状，不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_admission")
public class FePartnerAdmissionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String admissionNo;

    private Long partnerId;

    private String partnerName;

    private String roleType;

    private String source;

    private String status;

    private LocalDate submitDate;

    private String reviewBy;

    private LocalDateTime reviewTime;

    private String reviewOpinion;

    private BigDecimal score;

    private String formData;

    private String processInstId;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}