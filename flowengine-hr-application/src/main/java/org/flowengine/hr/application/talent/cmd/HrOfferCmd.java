package org.flowengine.hr.application.talent.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 录用 Offer 新增/修改入参（前端 HrOffer，types/api/hr/talent.ts L54-65）。
 * 20261117-chenweihua：salary 非负有效数字（offer.vue resolveSalary 口径）；写入侧留痕薪资掩码
 * 归 T5（薪资金段 maskSalary='****'），本 Cmd 明文承接；postId 服务端由职位关联需求推导
 * （resolveOffer postId=demand.postId，防客户端臆造），不接受入参；
 * entryDate/expireDate 'yyyy-MM-dd' 字符串透传（有效期不得晚于入职日），空串↔null 互映射；
 * status/processInstanceId 服务端维护（创建置 draft，送审/发出/接受/拒绝/过期动作归 T5）；
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrOfferCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 候选人 hr_candidate.id（创建必填，须存在） */
    private Long candidateId;

    /** 应聘职位 hr_job_posting.id（创建必填，须存在；postId 由其关联需求推导） */
    private Long postingId;

    /** 拟定职级 hr_job_level.id（创建必填须存在，offerFieldsError「职级不存在」；存量未定级行落 null） */
    private Long levelId;

    /** 拟定月薪（元/月，非负有效数字） */
    private BigDecimal salary;

    /** 拟入职日期 yyyy-MM-dd（创建必填，有效日历日） */
    private String entryDate;

    /** Offer 有效期截止日 yyyy-MM-dd（创建必填，不得晚于入职日——接受须先于入职） */
    private String expireDate;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
