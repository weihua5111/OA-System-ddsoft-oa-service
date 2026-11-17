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
 * 20261116-chenweihua
 * 课程报名持久化对象（fe_partner_portal_enrollment，迁移 41）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * enrolled_at/completed_at/cert_valid_to 是 date 列（demo 日期粒度），用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_portal_enrollment")
public class FePartnerPortalEnrollmentPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private Long courseId;

    private String status;

    private Integer progress;

    private LocalDate enrolledAt;

    private LocalDate completedAt;

    private String certNo;

    private LocalDate certValidTo;

    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
