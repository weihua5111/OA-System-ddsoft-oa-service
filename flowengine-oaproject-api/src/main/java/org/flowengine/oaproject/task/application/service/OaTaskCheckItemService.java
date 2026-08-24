package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckProgressVO;

import java.util.List;

public interface OaTaskCheckItemService {

    List<OaTaskCheckItemVO> getCheckList(Long taskId);

    OaTaskCheckProgressVO getCheckProgress(Long taskId);

    Long addCheckItem(OaTaskCheckItemCreateDTO dto, Long userId);

    void updateCheckItem(Long id, String content, Long userId);

    void toggleCheckItem(Long id, boolean isChecked, Long userId, String userName);

    void deleteCheckItem(Long id, Long userId);

    void reorderCheckItems(List<OaTaskCheckItemCreateDTO> items, Long userId);

    void batchAddCheckItems(Long taskId, List<String> contents, Long userId);
}
