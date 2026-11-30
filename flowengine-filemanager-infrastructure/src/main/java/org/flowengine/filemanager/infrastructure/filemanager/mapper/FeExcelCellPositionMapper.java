package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelCellPositionPO;

import java.util.List;
import java.util.Map;

/**
 * Mapper
 * 对应j系统 FileContentReadingDao
 */
@Mapper
public interface FeExcelCellPositionMapper {

    /**
     */
    FeExcelCellPositionPO selectByCondition(@Param("uniqueId") String uniqueId,
                                            @Param("fileNum") String fileNum,
                                            @Param("sheetName") String sheetName,
                                            @Param("cellColmn") String cellColmn);

    /**
     */
    int insert(FeExcelCellPositionPO po);

    /**
     */
    int update(FeExcelCellPositionPO po);

    /**
     */
    int deleteByFileAndCell(@Param("fileNum") String fileNum,
                            @Param("sheetName") String sheetName,
                            @Param("cellColmn") String cellColmn,
                            @Param("cellRowNum") Integer cellRowNum);

    /**
     */
    int deleteByFileNum(@Param("fileNum") String fileNum);
}
