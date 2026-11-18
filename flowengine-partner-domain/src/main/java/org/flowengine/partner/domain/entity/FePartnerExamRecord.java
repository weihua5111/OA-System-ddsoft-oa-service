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
 * 考试记录（契约 05 卷 §5.5 专项族 training，表 fe_partner_exam_record）。
 * 20261116-chenweihua：运行期交易数据（recordExam 产生），不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.12 为准
 * （id/partnerId/courseId/enrollmentId/score/attempt/examAt/examiner）。
 * examAt 是日期粒度 yyyy-MM-dd，String 承接，PO date 列。score 是 0–100 整数。
 *
 * <p>结业才可考；通过线 80；同伙伴同课程最多 3 次（含首考）；通过后不可重考。
 */
@Data
@Accessors(chain = true)
public class FePartnerExamRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴主档 id（取自报名记录） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 课程目录 id（取自报名记录） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long courseId;

    /** 报名记录 id（考试入参，须已结业） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long enrollmentId;

    /** 考试分数 0–100 整数（≥80 通过） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer score;

    /** 第几次考试（同伙伴同课程累加，含首考，上限 3） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer attempt;

    /** 考试日期 yyyy-MM-dd */
    private String examAt;

    /** 考官 */
    private String examiner;

    /** 乐观锁版本号 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
    private String remark;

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