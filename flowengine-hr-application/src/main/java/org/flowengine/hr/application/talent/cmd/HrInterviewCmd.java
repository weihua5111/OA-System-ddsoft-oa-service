package org.flowengine.hr.application.talent.cmd;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 面试记录新增/修改入参（前端 HrInterview，types/api/hr/talent.ts L42-53）。
 * 20261117-chenweihua：契约 time 字段映射 interviewTime（time 为 SQL 类型名，schema COMMENT
 * 保留字口径，照 B1 punchTime 先例），'yyyy-MM-dd HH:mm[:ss]' 字符串透传，空串↔null 服务层互映射；
 * status 承载状态机推进（scheduled→done 评价登记 / done→passed|failed 终面裁决，
 * interview.vue INTERVIEW_TRANSITIONS 口径），创建服务端置 scheduled；
 * scores JSON 整块 [{dimension, score}]（评价登记门消费）；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrInterviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 候选人 hr_candidate.id（创建必填，须存在） */
    private Long candidateId;

    /** 应聘职位 hr_job_posting.id（创建必填，须存在） */
    private Long postingId;

    /** 面试轮次（1~3 整数，interview-schedule-modal fieldsError 口径） */
    private Integer round;

    /** 面试官 sys_user.user_id（创建必填，员工投影须存在） */
    private Long interviewerId;

    /**
     * 面试时刻 yyyy-MM-dd HH:mm[:ss]（契约 time 字段映射此名；创建必填，空串↔null 互映射）。
     * 20261117-chenweihua 修复轮 R1：@JsonProperty("time") 对齐 talent.ts 契约键——
     * 前端提交 time，无别名则入参落 null 被排期门误拒。
     */
    @JsonProperty("time")
    private String interviewTime;

    /** 面试地点（创建必填） */
    private String location;

    /** 评分数组 JSON 文本 [{dimension, score}]（契约 scores），整块透传；评价登记时逐行校验 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String scores;

    /** 面试评价（契约 comment；评价登记必填，空串原样存取） */
    private String comment;

    /** 目标状态（修改携带：scheduled 排期编辑 / done 评价登记 / passed|failed 终面裁决；创建不接受） */
    private String status;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;

    /**
     * 评分行（契约 scores 元素 {dimension, score}，interview-eval-modal evalError 消费：
     * 维度非空、得分 0~100 有效数字）。
     */
    @Data
    public static class ScoreRow implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 评分维度（如：专业能力/沟通表达） */
        private String dimension;

        /** 维度得分（0~100） */
        private BigDecimal score;
    }
}
