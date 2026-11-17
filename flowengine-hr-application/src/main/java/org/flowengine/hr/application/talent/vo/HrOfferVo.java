package org.flowengine.hr.application.talent.vo;

import lombok.Data;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 录用 Offer 出参（契约 HrOffer，types/api/hr/talent.ts L54-65）。
 * 20261117-chenweihua：B3-T5 薪资字段级掩码（R49）——无 SALARY_VIEW 持码者 salary 置 null
 * （前端展示「授权可见」），持码明文；只读投影拷贝掩码，禁改原实体（防污染回写）。
 * 契约 null 归一（T4 跟踪③，照 B2 VO 互映射口径）：processInstanceId/levelId DB null → 空串；
 * entryDate/expireDate DB null → 空串（string 契约同型归一）。
 */
@Data
public class HrOfferVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（字符串出参防前端精度丢失） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 候选人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long candidateId;

    /** 应聘职位 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postingId;

    /** 拟录岗位 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 拟定职级（契约 levelId 字符串；未定级 null → 空串） */
    private String levelId;

    /** 拟定月薪（元/月；无 SALARY_VIEW → null 掩码，前端展示「授权可见」） */
    private BigDecimal salary;

    /** 拟入职日期 yyyy-MM-dd（null → 空串） */
    private String entryDate;

    /** Offer 有效期截止日 yyyy-MM-dd（null → 空串） */
    private String expireDate;

    /** 状态机：draft/pending/sent/accepted/rejected/expired */
    private String status;

    /** 审批流程实例 id（审批预留；null → 空串） */
    private String processInstanceId;

    /** 乐观锁版本号（出参保留，照 B1） */
    private Integer revision;

    /** 备注 */
    private String remark;

    /** 实体 → VO（只读投影，无副作用；canSalary=false 时 salary 置 null，不改原实体） */
    public static HrOfferVo from(HrOffer entity, boolean canSalary) {
        HrOfferVo vo = new HrOfferVo();
        vo.setId(entity.getId());
        vo.setCandidateId(entity.getCandidateId());
        vo.setPostingId(entity.getPostingId());
        vo.setPostId(entity.getPostId());
        vo.setLevelId(entity.getLevelId() == null ? "" : String.valueOf(entity.getLevelId()));
        vo.setSalary(canSalary ? entity.getSalary() : null);
        vo.setEntryDate(entity.getEntryDate() == null ? "" : entity.getEntryDate().toString());
        vo.setExpireDate(entity.getExpireDate() == null ? "" : entity.getExpireDate().toString());
        vo.setStatus(entity.getStatus());
        vo.setProcessInstanceId(entity.getProcessInstanceId() == null ? "" : entity.getProcessInstanceId());
        vo.setRevision(entity.getRevision());
        vo.setRemark(entity.getRemark());
        return vo;
    }
}