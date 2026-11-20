package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskLogVO;

import java.util.List;

/**
 * 任务操作日志服务（B-P2-03）
 *
 * <p>复用既有审计表 {@code collab_task_log}，提供查询/导出与统一写入口，禁止删除（审计留痕）。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskLogService {

    /**
     * 20261120-chenweihua 统一操作日志写入口：各任务服务在操作成功后调用，
     * 与 OaTaskServiceImpl 既有 writeLog 同口径（字段/时间语义一致），审计只增不删。
     *
     * @param taskId       任务ID
     * @param actionType   操作类型（create/update/status/view/acceptance 等）
     * @param desc         操作中文描述（前端日志页直接展示）
     * @param before       变更前值（可空）
     * @param after        变更后值（可空）
     * @param operatorId   操作人ID
     * @param operatorName 操作人姓名
     */
    void record(Long taskId, String actionType, String desc,
                String before, String after, Long operatorId, String operatorName);

    /**
     * 分页查询操作日志。
     */
    IPage<OaTaskLogVO> pageLog(Long taskId, Long operatorId, String actionType,
                               long pageNo, long pageSize);

    /**
     * 查询某任务全部操作日志（按时间正序，前端组装前后对比）。
     */
    List<OaTaskLogVO> listByTask(Long taskId);

    /**
     * 导出 CSV（含前后值 diff），返回 CSV 文本。
     */
    String exportCsv(Long taskId, Long operatorId, String actionType);
}