package org.flowengine.database.service;

import org.flowengine.database.domain.dto.RowUpdateDTO;
import org.flowengine.database.domain.dto.SqlPreviewDTO;

import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 表数据行编辑服务（B2）。
 *
 * @author chenweihua
 */
public interface ITableDataService {

    /**
     * 更新单行，返回更新后的完整行。
     *
     * @param connectionId 连接ID
     * @param table        表名
     * @param dto          更新请求
     * @param userId       操作人ID
     * @param operator     操作人
     * @param ipAddress    来源IP
     * @return 更新后的整行
     */
    Map<String, Object> updateRow(Long connectionId, String table, RowUpdateDTO dto,
                                  Long userId, String operator, String ipAddress);

    /**
     * 删除单行（需 confirm=true）。
     */
    int deleteRow(Long connectionId, String table, RowUpdateDTO dto,
                  Long userId, String operator, String ipAddress);

    /**
     * 插入单行，返回插入后的完整行。
     */
    Map<String, Object> insertRow(Long connectionId, String table, RowUpdateDTO dto,
                                  Long userId, String operator, String ipAddress);

    /**
     * 预览将要执行的 SQL（不执行）。
     */
    SqlPreviewDTO previewUpdate(Long connectionId, String table, RowUpdateDTO dto);

    /**
     * 预览删除的 SQL（不执行）。
     */
    SqlPreviewDTO previewDelete(Long connectionId, String table, RowUpdateDTO dto);

    /**
     * 预览插入的 SQL（不执行）。
     */
    SqlPreviewDTO previewInsert(Long connectionId, String table, RowUpdateDTO dto);

    /**
     * 批量更新：<b>要么全成功，要么全回滚</b>。
     *
     * @return 每行的执行明细（成功行数 / 失败原因）
     */
    Map<String, Object> batchUpdate(Long connectionId, String table, List<RowUpdateDTO> updates,
                                    Long userId, String operator, String ipAddress);
}