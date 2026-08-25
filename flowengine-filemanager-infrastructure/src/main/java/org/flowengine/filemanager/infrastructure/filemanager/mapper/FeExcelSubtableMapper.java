package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelSubtablePO;

import java.util.List;

/**
 * 20260603-Excel子表配置 Mapper
 * 对应j系统 FileContentReadingDao
 */
@Mapper
public interface FeExcelSubtableMapper {

    /**
     * 20260603-根据ID查询
     */
    FeExcelSubtablePO selectById(@Param("id") Long id);

    /**
     * 20260603-根据文件ID查询
     */
    List<FeExcelSubtablePO> selectByFileId(@Param("fileId") String fileId);

    /**
     * 20260603-检查是否存在子表配置
     */
    int countByCondition(@Param("fileId") String fileId,
                        @Param("excelColumn") String excelColumn,
                        @Param("startRowNum") Integer startRowNum,
                        @Param("endRowNum") Integer endRowNum);

    /**
     * 20260603-插入子表配置
     */
    int insert(FeExcelSubtablePO po);

    /**
     * 20260603-删除子表配置
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-删除指定行范围的数据
     */
    int deleteByFileAndColumn(@Param("fileId") String fileId,
                              @Param("excelColumn") String excelColumn,
                              @Param("rowNum") Integer rowNum);

    /**
     * 20260603-根据文件ID删除所有子表配置
     */
    int deleteByFileId(@Param("fileId") String fileId);
}
