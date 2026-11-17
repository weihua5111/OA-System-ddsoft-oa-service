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
 * 考试记录持久化对象（fe_partner_exam_record，迁移 42）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * exam_at 是 date 列（demo 日期粒度），用 LocalDate 落库；score/attempt 是 integer。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_exam_record")
public class FePartnerExamRecordPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private Long courseId;

    private Long enrollmentId;

    private Integer score;

    private Integer attempt;

    private LocalDate examAt;

    private String examiner;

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