package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.ExcelCellPosition;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.ExcelSubtable;
import java.util.List;
import java.util.Map;

/** ExcelRepository（domain 端口）。 */
public interface ExcelRepository {

    ExcelCellPosition selectByCondition(String uniqueId, String fileNum, String sheetName, String cellColmn);
    int insert(ExcelCellPosition po);
    int update(ExcelCellPosition po);
    int deleteByFileAndCell(String fileNum, String sheetName, String cellColmn, Integer cellRowNum);
    int deleteByFileNum(String fileNum);
    ExcelSubtable selectById(Long id);
    List<ExcelSubtable> selectByFileId(String fileId);
    int countByCondition(String fileId, String excelColumn, Integer startRowNum, Integer endRowNum);
    int insert(ExcelSubtable po);
    int deleteById(Long id);
    int deleteByFileAndColumn(String fileId, String excelColumn, Integer rowNum);
    int deleteByFileId(String fileId);
}
