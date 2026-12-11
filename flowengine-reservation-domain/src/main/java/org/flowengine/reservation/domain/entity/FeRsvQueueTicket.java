package org.flowengine.reservation.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.reservation.domain.enums.QueueTicketStatusEnum;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 排队叫号票。
 * 政务大厅、医院分诊这类现场场景要「人到厅再排队」，
 * 与预约是两套时间轴——预约约的是未来时段，叫号排的是此刻的先后顺序。
 * 混在一起会让「我约了 10 点」和「我排在第 3 位」互相打架。
 *
 * <p>status_labels_snapshot 把大屏要显示的文案在取号时快照下来：
 * 大屏每 5 秒轮询一次，若每次再去联查门户配置，配置一旦变更所有屏幕会同时闪烁变词。
 */
@Data
@Accessors(chain = true)
public class FeRsvQueueTicket implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String ticketNo;
    private String bizForm;
    private Long orderId;
    private Long resourceId;

    /** 队列类型，如 window_a、triage */
    private String queueType;

    private Long windowId;

    /** 被叫次数，过号重排后累加 */
    private Integer callCount;

    private LocalDateTime calledTime;

    /** waiting 等待 / calling 呼叫中 / passed 已过号 / done 已完成 */
    private String status;

    /** 过号处理策略 requeue 重排末位 / void 作废 / reschedule 改约 */
    private String passedPolicy;

    /** 大屏显示名快照 JSON */
    private String statusLabelsSnapshot;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    /**
     * 状态的展示标签（大屏与叫号提示共用）。
     * 状态为空返回 null；未知状态码原样返回——宁可显示原始码，
     * 也不能把不认识的状态显示成空白让现场无从判断。
     */
    public String statusLabel() {
        if (this.status == null) {
            return null;
        }
        for (QueueTicketStatusEnum item : QueueTicketStatusEnum.values()) {
            if (item.getCode().equals(this.status)) {
                return item.getLabel();
            }
        }
        return this.status;
    }
}
