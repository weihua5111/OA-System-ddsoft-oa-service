package org.flowengine.community.application.oa.service;

import java.util.List;
import java.util.Map;

/**
 * OA任务检查项服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskCheckListService {

    List<Map<String, Object>> findCheckList(String taskId);

    Map<String, Object> findCheckItemDetail(String id);

    String addCheckItem(Map<String, Object> data, String userId);

    void updateCheckItem(String id, String content, String userId);

    void toggleCheckItem(String id, boolean isChecked, String userId, String userName);

    Map<String, Object> countProgress(String taskId);

    void reorderCheckItems(List<Map<String, Object>> items, String userId);

    void deleteCheckItem(String id, String userId);
}
