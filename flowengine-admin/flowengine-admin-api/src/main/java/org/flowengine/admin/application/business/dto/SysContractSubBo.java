package org.flowengine.admin.application.business.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 合同子资源的局部请求体（状态流转 / 工单评价 / 变更审批）
 *
 * <p>20261104-chenweihua 为什么只有这三组、其余子资源直接用实体收参：</p>
 * <ul>
 *   <li>发票、任务、工单、变更、结算、收付流水的新增与编辑是「整行表单提交」，字段与表列一一对应，
 *       再套一层 Bo 只是把十几个字段抄第二遍，改列名时要同时改两处。</li>
 *   <li>这三个入口不是整行：它们只碰两三列，用实体收参会让 MP 的「null 不更新」与
 *       「整行覆盖」两套语义混在同一个方法上，也就无法保证「改状态不会清空描述」。</li>
 *   <li>工单评价与变更审批的入参里根本没有实体字段（score/comment/approved 都不落业务列），
 *       硬塞进实体反而要在表上加无意义的列。</li>
 * </ul>
 */
public class SysContractSubBo {

    /** 任务状态流转：前端需求说明的「完成 / 取消」只传目标状态 */
    @Data
    public static class StatusItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        /** 目标状态码：pending / processing / completed / cancelled，合法性由服务层校验 */
        private String status;
    }

    /** 工单满意度评价：评分 + 文字，两者都不参与工单状态流转 */
    @Data
    public static class EvaluateItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        /** 评分 1-5 */
        private Integer score;

        /** 评价内容，可空 */
        private String comment;
    }

    /** 变更审批结论 */
    @Data
    public static class ApproveItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        /** 是否通过：用包装类型而非 boolean，缺省 false 会把「没传字段」误判成「驳回」 */
        private Boolean approved;

        /** 审批意见，可空 */
        private String comment;
    }
}
