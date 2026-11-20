package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckProgressVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckRecordCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckRecordVO;

import java.util.List;

public interface OaTaskCheckItemService {

    List<OaTaskCheckItemVO> getCheckList(Long taskId);

    OaTaskCheckProgressVO getCheckProgress(Long taskId);

    Long addCheckItem(OaTaskCheckItemCreateDTO dto, Long userId);

    /**
     * 编辑检查事项（20261120：仅新建人可编辑；支持标题/子任务/周期/下次检查日/截止日/检查人）。
     * 检查人/截止日/下次检查日传 null 表示清空，其余字段非 null 才更新。
     */
    void updateCheckItem(Long id, OaTaskCheckItemCreateDTO dto, Long userId);

    void toggleCheckItem(Long id, boolean isChecked, Long userId, String userName);

    void deleteCheckItem(Long id, Long userId);

    void reorderCheckItems(List<OaTaskCheckItemCreateDTO> items, Long userId);

    /**
     * 批量新建检查事项（同样受「必须关联直接子任务」不变式约束）。
     *
     * <p>20261023-chenweihua：新增 subTaskId 入参，整批共用一个子任务与默认周期。
     */
    void batchAddCheckItems(Long taskId, Long subTaskId, List<String> contents, Long userId);

    /**
     * 追加一次定时检查记录，并按检查周期顺延下一次的 next_check_date。
     *
     * <p>20261023-chenweihua：检查历史只增不改，标记完成由本次结果的 finished 表达。
     */
    Long addCheckRecord(OaTaskCheckRecordCreateDTO dto, Long userId, String userName);

    /** 查询某检查事项的全部检查记录（按检查日期倒序）。 */
    List<OaTaskCheckRecordVO> listCheckRecords(Long checkItemId);
}
