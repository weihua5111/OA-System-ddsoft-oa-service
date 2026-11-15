package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 伙伴资质证照持久化对象（fe_partner_qualification）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * issue_date/expire_date 是 date 列，用 LocalDate 落库；remark 列不在对外形状，不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_qualification")
public class FePartnerQualificationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String qualType;

    private String qualName;

    private String certNo;

    private String issueOrg;

    private LocalDate issueDate;

    private LocalDate expireDate;

    private String status;

    private String fileName;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
