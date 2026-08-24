package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskLogVO;

import java.util.List;

/**
 * 任务操作日志服务（B-P2-03）
 *
 * <p>复用既有审计表 {@code collab_task_log}，仅提供查询/导出，禁止删除（审计留痕）。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskLogService {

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