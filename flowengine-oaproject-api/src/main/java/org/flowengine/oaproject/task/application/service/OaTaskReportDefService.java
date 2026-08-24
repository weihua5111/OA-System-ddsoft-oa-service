package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskReportDefDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportDefVO;

import java.util.List;
import java.util.Map;

/**
 * 自定义报表服务（B-P4-01：配置存储 + 订阅调度生成）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskReportDefService {

    /**
     * 保存报表定义（有 id 更新、无 id 新增）。
     */
    Long save(OaTaskReportDefDTO dto, Long userId);

    /**
     * 查询我的报表定义。
     */
    List<OaTaskReportDefVO> listMine(Long userId);

    /**
     * 删除报表定义。
     */
    void delete(Long id, Long userId);

    /**
     * 立即生成一次报表（按配置 scope 汇总任务统计，刷新 lastGenerateTime）。
     *
     * @return 生成结果（任务/状态分布等摘要）
     */
    List<Map<String, Object>> generate(Long id);

    /**
     * 订阅调度：对启用的订阅报表批量生成（定时任务调用）。
     */
    int generateSubscribed();
}