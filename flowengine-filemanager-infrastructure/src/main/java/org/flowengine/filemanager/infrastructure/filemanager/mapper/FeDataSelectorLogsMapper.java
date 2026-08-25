package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorLogsPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 20260603-数据选择器日志 Mapper
 * 对应j系统 HaoFileDataSelectorLogsDao
 */
@Mapper
public interface FeDataSelectorLogsMapper {

    /**
     * 20260603-根据ID查询
     */
    FeDataSelectorLogsPO selectById(@Param("id") Long id);

    /**
     * 20260603-查询日志列表（分页）
     */
    List<FeDataSelectorLogsPO> selectLogsList(@Param("selectorId") Long selectorId,
                                               @Param("queryUserId") String queryUserId,
                                               @Param("keyword") String keyword,
                                               @Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime,
                                               @Param("offset") int offset,
                                               @Param("limit") int limit);

    /**
     * 20260603-查询日志总数
     */
    Integer selectLogsListCount(@Param("selectorId") Long selectorId,
                               @Param("queryUserId") String queryUserId,
                               @Param("keyword") String keyword,
                               @Param("startTime") LocalDateTime startTime,
                               @Param("endTime") LocalDateTime endTime);

    /**
     * 20260603-插入日志
     */
    int insert(FeDataSelectorLogsPO po);

    /**
     * 20260603-更新日志
     */
    int updateById(FeDataSelectorLogsPO po);

    /**
     * 20260603-删除日志
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-根据选择器ID删除所有日志
     */
    int deleteBySelectorId(@Param("selectorId") Long selectorId);

    /**
     * 20260603-根据时间范围删除旧日志
     */
    int deleteOldLogs(@Param("days") int days);
}
