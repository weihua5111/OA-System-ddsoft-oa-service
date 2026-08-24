package org.flowengine.community.application.oa.service;

import java.util.List;
import java.util.Map;

/**
 * OA任务日志服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskLogService {

    List<Map<String, Object>> findLogList(String taskId);

    void createLog(Map<String, Object> data, String userId);

    void deleteLog(String id, String userId);
}
