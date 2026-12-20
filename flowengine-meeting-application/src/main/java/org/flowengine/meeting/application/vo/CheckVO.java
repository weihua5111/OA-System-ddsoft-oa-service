package org.flowengine.meeting.application.vo;

import lombok.Data;

import java.util.List;

/**
 * 冲突预检结果。前端 findConflicts 只消费 available + conflicts。
 */
@Data
public class CheckVO {

    private boolean available;
    private List<ReservationVO> conflicts;
}
