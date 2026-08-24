package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelCellPositionPO;

import java.util.List;
import java.util.Map;

/**
 * 20260603-Excel单元格位置 Mapper
 * 对应j系统 FileContentReadingDao
 */
@Mapper
public interface FeExcelCellPositionMapper {

    /**
     * 20260603-根据条件查询单元格位置
     */
    FeExcelCellPositionPO selectByCondition(@Param("uniqueId") String uniqueId,
                                            @Param("fileNum") String fileNum,
                                            @Param("sheetName") String sheetName,
                                            @Param("cellColmn") String cellColmn);

    /**
     * 20260603-插入单元格位置
     */
    int insert(FeExcelCellPositionPO po);

    /**
     * 20260603-更新单元格位置
     */
    int update(FeExcelCellPositionPO po);

    /**
     * 20260603-删除单元格位置
     */
    int deleteByFileAndCell(@Param("fileNum") String fileNum,
                            @Param("sheetName") String sheetName,
                            @Param("cellColmn") String cellColmn,
                            @Param("cellRowNum") Integer cellRowNum);

    /**
     * 20260603-根据文件删除所有单元格位置
     */
    int deleteByFileNum(@Param("fileNum") String fileNum);
}
