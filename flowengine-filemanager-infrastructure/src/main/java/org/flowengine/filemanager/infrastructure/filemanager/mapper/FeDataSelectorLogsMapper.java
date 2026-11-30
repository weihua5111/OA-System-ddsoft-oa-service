package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorLogsPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Mapper
 * 对应j系统 HaoFileDataSelectorLogsDao
 */
@Mapper
public interface FeDataSelectorLogsMapper {

    /**
     */
    FeDataSelectorLogsPO selectById(@Param("id") Long id);

    /**
     */
    List<FeDataSelectorLogsPO> selectLogsList(@Param("selectorId") Long selectorId,
                                               @Param("queryUserId") String queryUserId,
                                               @Param("keyword") String keyword,
                                               @Param("startTime") LocalDateTime startTime,
                                               @Param("endTime") LocalDateTime endTime,
                                               @Param("offset") int offset,
                                               @Param("limit") int limit);

    /**
     */
    Integer selectLogsListCount(@Param("selectorId") Long selectorId,
                               @Param("queryUserId") String queryUserId,
                               @Param("keyword") String keyword,
                               @Param("startTime") LocalDateTime startTime,
                               @Param("endTime") LocalDateTime endTime);

    /**
     */
    int insert(FeDataSelectorLogsPO po);

    /**
     */
    int updateById(FeDataSelectorLogsPO po);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    int deleteBySelectorId(@Param("selectorId") Long selectorId);

    /**
     */
    int deleteOldLogs(@Param("days") int days);
}
