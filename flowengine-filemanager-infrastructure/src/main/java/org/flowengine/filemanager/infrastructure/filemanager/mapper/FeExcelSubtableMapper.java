package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelSubtablePO;

import java.util.List;

/**
 * Mapper
 * 对应j系统 FileContentReadingDao
 */
@Mapper
public interface FeExcelSubtableMapper {

    /**
     */
    FeExcelSubtablePO selectById(@Param("id") Long id);

    /**
     */
    List<FeExcelSubtablePO> selectByFileId(@Param("fileId") String fileId);

    /**
     */
    int countByCondition(@Param("fileId") String fileId,
                        @Param("excelColumn") String excelColumn,
                        @Param("startRowNum") Integer startRowNum,
                        @Param("endRowNum") Integer endRowNum);

    /**
     */
    int insert(FeExcelSubtablePO po);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    int deleteByFileAndColumn(@Param("fileId") String fileId,
                              @Param("excelColumn") String excelColumn,
                              @Param("rowNum") Integer rowNum);

    /**
     */
    int deleteByFileId(@Param("fileId") String fileId);
}
