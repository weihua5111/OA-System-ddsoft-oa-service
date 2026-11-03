package org.flowengine.crm.api.vo;

import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmApprovalFlow;

import java.util.List;

/**
 * CRM 单据详情（BP-04）。
 *
 * <p>20261104-chenweihua：原先六个详情页各自去调「单据 + 审批单 + 关联数据」三四个接口，
 * 再在前端把状态翻译成「现在能做什么」—— 状态判定散在三个地方
 * （订单的变体表、工单与任务的模板 v-if），而且**前端算出来的显隐不是安全边界**。
 *
 * <p>本 VO 把这三件事一次给全：
 * <ul>
 *   <li>{@code doc}：单据主体（形状随 {@code docType} 变化）；</li>
 *   <li>{@code actions}：当前状态下**服务端放行**的动作码 —— 前端据此渲染按钮；</li>
 *   <li>{@code flow}：审批动作轨迹 —— 单据动态区直接渲染，不再在前端硬拼。</li>
 * </ul>
 *
 * <p><b>actions 是服务端口径</b>：动作端点上用同一套规则拒绝非法动作，
 * 所以「页面给了按钮」与「服务端会放行」天然一致。
 */
@Data
public class CrmDocDetailVO {

    /** 单据域：order / payment / refund / reimbursement / work_order / task */
    private String docType;

    /** 单据 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long docId;

    /** 当前状态码 */
    private String status;

    /** 当前状态中文 */
    private String statusLabel;

    /**
     * 当前状态下可执行的动作码（有序）。
     * 取值见 domain 的 CrmDocActionEnum；前端按码映射成按钮。
     */
    private List<String> actions;

    /** 关联审批单；该单据没有审批单时为 null */
    private FeCrmApproval approval;

    /** 审批动作轨迹（按步序、时间正序）；没有动作时是空数组，不是 null */
    private List<FeCrmApprovalFlow> flow;

    /** 单据主体；形状随 docType 变化 */
    private Object doc;
}
