package org.flowengine.filemanager.infrastructure.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.ExcelCellPosition;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.ExcelSubtable;
import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.ExcelRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeExcelCellPositionMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeExcelSubtableMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelCellPositionPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelSubtablePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** ExcelRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class ExcelRepositoryImpl implements ExcelRepository {

    private final org.flowengine.filemanager.infrastructure.filemanager.mapper.FeExcelCellPositionMapper cellPositionMapper;
    private final org.flowengine.filemanager.infrastructure.filemanager.mapper.FeExcelSubtableMapper subtableMapper;

    @Override
    public ExcelCellPosition selectByCondition(String uniqueId, String fileNum, String sheetName, String cellColmn) {
        return BeanUtil.copyProperties(cellPositionMapper.selectByCondition(uniqueId, fileNum, sheetName, cellColmn), ExcelCellPosition.class);
    }

    @Override
    public int insert(ExcelCellPosition po) {
        return cellPositionMapper.insert(BeanUtil.copyProperties(po, FeExcelCellPositionPO.class));
    }

    @Override
    public int update(ExcelCellPosition po) {
        return cellPositionMapper.update(BeanUtil.copyProperties(po, FeExcelCellPositionPO.class));
    }

    @Override
    public int deleteByFileAndCell(String fileNum, String sheetName, String cellColmn, Integer cellRowNum) {
        return cellPositionMapper.deleteByFileAndCell(fileNum, sheetName, cellColmn, cellRowNum);
    }

    @Override
    public int deleteByFileNum(String fileNum) {
        return cellPositionMapper.deleteByFileNum(fileNum);
    }

    @Override
    public ExcelSubtable selectById(Long id) {
        return BeanUtil.copyProperties(subtableMapper.selectById(id), ExcelSubtable.class);
    }

    @Override
    public List<ExcelSubtable> selectByFileId(String fileId) {
        return subtableMapper.selectByFileId(fileId).stream().map(x -> BeanUtil.copyProperties(x, ExcelSubtable.class)).toList();
    }

    @Override
    public int countByCondition(String fileId, String excelColumn, Integer startRowNum, Integer endRowNum) {
        return subtableMapper.countByCondition(fileId, excelColumn, startRowNum, endRowNum);
    }

    @Override
    public int insert(ExcelSubtable po) {
        return subtableMapper.insert(BeanUtil.copyProperties(po, FeExcelSubtablePO.class));
    }

    @Override
    public int deleteById(Long id) {
        return subtableMapper.deleteById(id);
    }

    @Override
    public int deleteByFileAndColumn(String fileId, String excelColumn, Integer rowNum) {
        return subtableMapper.deleteByFileAndColumn(fileId, excelColumn, rowNum);
    }

    @Override
    public int deleteByFileId(String fileId) {
        return subtableMapper.deleteByFileId(fileId);
    }
}
