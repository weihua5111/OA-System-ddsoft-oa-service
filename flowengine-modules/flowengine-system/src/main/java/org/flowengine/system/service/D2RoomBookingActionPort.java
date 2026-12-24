package org.flowengine.system.service;

import org.flowengine.system.domain.SysD2AiProjection;

import java.util.List;
import java.util.Map;

/** D2-05-02 真双轨能力端口。 */
public interface D2RoomBookingActionPort {

    List<SysD2AiProjection> query(String status);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey);

    Map<String, Object> bookRoom(String roomId, String date, String startAt, String endAt, String requestKey);
}
