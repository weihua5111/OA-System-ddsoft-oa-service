package org.flowengine.system.service;

import org.flowengine.system.domain.SysD2AiProjection;

import java.util.List;
import java.util.Map;

/** D2-04-01 真双轨能力端口。 */
public interface D2ScheduleActionPort {

    List<SysD2AiProjection> query(String status);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey);

    Map<String, Object> createSchedule(String title, String startAt, String endAt, String requestKey);
}
