package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.common.core.exception.ServiceException;

import java.util.ArrayList;
import java.util.List;

/**
 * 工单（契约 Ticket）。flow 是四步流转；awaitConfirm 决定前端「确认/退回」按钮是否出现。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "工单")
public class IndTicket {

    private String id;

    private String type;

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private String title;

    private String initiator;

    private String createdAt;

    private String status;

    /** 灯色：good/normal/watch/warn/none */
    private String level;

    private List<IndTicketFlow> flow;

    private String feedback;

    /** 责任人已反馈、等待运监确认 */
    private Boolean awaitConfirm;

    // ==================== 领域规则 ====================
    // 原先散在 OpsWriteService 的 createTicket/checkTicketState/ticketAction 里，规则跟着数据走。
    // 工单号发号（countTickets）与时间戳生成留在应用层，实体只收纯装配与状态机。
    // 状态机（任务书 §4.2-10 要求 409）：approve/reject 需「待处理」；feedback 需「处理中」且审批步已完成；
    // confirm/return 需 awaitConfirm。动作集合以 TS 契约为准：approve/reject/feedback/confirm/return。

    /**
     * 新建装配：工单号与创建时间由应用层给出（发号需仓储、时间取当前），
     * 状态落「待处理」、feedback 空串、awaitConfirm=false，并铺四步流转。
     */
    public void initForCreate(IndTicketDraft draft, String id, String at) {
        this.id = id;
        this.type = draft.getType();
        this.indicatorId = draft.getIndicatorId();
        this.indicatorName = draft.getIndicatorName();
        this.unitId = draft.getUnitId();
        this.unitName = draft.getUnitName();
        this.title = draft.getTitle();
        this.initiator = draft.getInitiator();
        this.level = draft.getLevel();
        this.createdAt = at;
        this.status = "待处理";
        this.feedback = "";
        this.awaitConfirm = false;
        this.flow = buildInitFlow(at);
    }

    /**
     * 流转准入：未知动作 400、非法流转 409（任务书 §4.2-10）、流转数据不完整 500。
     * 校验顺序与原 ticketAction 逐字一致：先动作合法性，再状态机，最后流转数据完整性。
     */
    public void checkAction(String action) {
        if (!"approve".equals(action) && !"reject".equals(action) && !"feedback".equals(action)
            && !"confirm".equals(action) && !"return".equals(action)) {
            throw new ServiceException("未知工单操作：" + (action != null ? action : ""), 400);
        }
        boolean allowed = switch (action) {
            case "approve", "reject" -> "待处理".equals(this.status);
            case "feedback" -> "处理中".equals(this.status)
                && this.flow != null && this.flow.size() >= 2
                && Boolean.TRUE.equals(this.flow.get(1).getDone());
            case "confirm", "return" -> Boolean.TRUE.equals(this.awaitConfirm);
            default -> false;
        };
        if (!allowed) {
            throw new ServiceException("工单当前状态「" + this.status + "」不允许执行「" + action + "」操作", 409);
        }
        if (this.flow == null || this.flow.size() < 4) {
            throw new ServiceException("工单流转数据不完整", 500);
        }
    }

    /**
     * 状态迁移（须先过 {@link #checkAction}）：按动作改写流转步骤与状态。
     * reject 只回退审批步、不写时间；return 退回责任人重新处理（与原 switch 逐行一致）。
     */
    public void transition(String action, String remark, String at) {
        switch (action) {
            case "approve" -> {
                this.flow.get(1).setDone(true);
                this.flow.get(1).setTime(at);
                this.status = "处理中";
            }
            case "reject" -> {
                this.flow.get(0).setDone(true);
                this.flow.get(1).setDone(false);
                this.status = "待处理";
            }
            case "feedback" -> {
                this.flow.get(2).setDone(true);
                this.flow.get(2).setTime(at);
                this.feedback = remark != null && !remark.isBlank() ? remark : "已处理。";
                this.status = "处理中";
                this.awaitConfirm = true;
            }
            case "confirm" -> {
                this.flow.get(3).setDone(true);
                this.flow.get(3).setTime(at);
                this.status = "处理完成";
                this.awaitConfirm = false;
            }
            default -> {
                // return：退回责任人重新处理
                this.flow.get(2).setDone(false);
                this.awaitConfirm = false;
                this.status = "处理中";
            }
        }
    }

    /** 新建工单四步流转（actor 与演示层一致：运监发起/审批/反馈/确认） */
    private static List<IndTicketFlow> buildInitFlow(String at) {
        List<IndTicketFlow> flow = new ArrayList<>(4);
        flow.add(flowStep("运监发起", "张明", at, true));
        flow.add(flowStep("运监主管审批", "王强", "", false));
        flow.add(flowStep("责任人处理反馈", "陈莉", "", false));
        flow.add(flowStep("运监确认", "张明", "", false));
        return flow;
    }

    private static IndTicketFlow flowStep(String step, String actor, String time, boolean done) {
        IndTicketFlow f = new IndTicketFlow();
        f.setStep(step);
        f.setActor(actor);
        f.setTime(time);
        f.setDone(done);
        return f;
    }
}
