package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 评标记录（契约 06 卷 §6.5，表 fe_tender_evaluation，附录 A.100.25 Evaluation）。
 * 20261117-chenweihua：开标后预建（空 committee/scores/deviations，否则 drawExperts 被拦）。
 * weights 四 numeric 列装配 Map；committee/scores/deviations 落 text 列。
 * status committee_formed/reviewing/scored/reported；drawBatch=DR-{lotId}-{seed}、drawSeed 缺省 20261115。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderEvaluation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long lotId;

    private String method;

    /** 评分权重（price/tech/commercial/delivery） */
    private Map<String, BigDecimal> weights;

    /** 委员会 CommitteeMember[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String committee;

    /** 打分 EvalScore[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String scores;

    /** 打分偏离 ScoreDeviation[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String deviations;

    private String report;

    private String status;

    private String drawBatch;

    private Integer drawSeed;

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