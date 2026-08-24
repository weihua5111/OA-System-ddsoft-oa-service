package org.flowengine.filemanager.infrastructure.filemanager.mapper.office;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.PdfConversionRecordPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260405-PDF转换记录 Mapper
 */
@Mapper
public interface PdfConversionRecordMapper extends BaseMapper<PdfConversionRecordPO> {

    /**
     * 根据任务ID查询
     */
    PdfConversionRecordPO selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据源文件ID查询
     */
    List<PdfConversionRecordPO> selectBySourceFileId(@Param("sourceFileId") Long sourceFileId);

    /**
     * 查询过期记录
     */
    List<PdfConversionRecordPO> selectExpiredRecords(@Param("expireTime") LocalDateTime expireTime);

    /**
     * 查询待清理的缓存记录
     */
    List<PdfConversionRecordPO> selectRecordsToCleanup(@Param("now") LocalDateTime now);
}
