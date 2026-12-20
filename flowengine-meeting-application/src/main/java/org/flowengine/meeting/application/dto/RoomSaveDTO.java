package org.flowengine.meeting.application.dto;

import java.util.List;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record RoomSaveDTO(Long id, String name, String building, String floor, Integer capacity, List<String> devices, List<String> services, Object images, Integer photos, List<Integer> openDays, String openBegin, String openEnd, String status, Integer sort, String remark) {
}
