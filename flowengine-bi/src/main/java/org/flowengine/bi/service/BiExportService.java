package org.flowengine.bi.service;

import org.flowengine.bi.domain.vo.BiExportTaskVo;

import java.util.List;
import java.util.Map;

/**
 * BI导出服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BiExportService {

    /**
     * 同步导出Excel
     *
     * @param params 导出参数
     * @return 导出结果
     */
    Map<String, Object> exportExcel(Map<String, Object> params);

    /**
     * 同步导出PDF
     *
     * @param params 导出参数
     * @return 导出结果
     */
    Map<String, Object> exportPdf(Map<String, Object> params);

    /**
     * 异步导出
     *
     * @param params 导出参数
     * @param userId 用户ID
     * @param userName 用户名
     * @return 任务ID
     */
    Long exportAsync(Map<String, Object> params, Long userId, String userName);

    /**
     * 查询导出任务状态
     *
     * @param taskId 任务ID
     * @return 任务状态
     */
    BiExportTaskVo getTaskStatus(Long taskId);

    /**
     * 下载导出文件
     *
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 文件路径
     */
    String downloadFile(Long taskId, Long userId);

    /**
     * 获取导出历史
     *
     * @param userId 用户ID
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 导出历史列表
     */
    List<BiExportTaskVo> getExportHistory(Long userId, Integer pageNo, Integer pageSize);

    /**
     * 删除导出任务
     *
     * @param taskId 任务ID
     * @param userId 用户ID
     */
    void deleteTask(Long taskId, Long userId);

    /**
     * 处理异步导出任务
     *
     * @param taskId 任务ID
     */
    void processAsyncExport(Long taskId);
}
