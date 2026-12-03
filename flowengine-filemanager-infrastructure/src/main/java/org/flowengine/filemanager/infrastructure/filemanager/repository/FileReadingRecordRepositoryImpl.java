package org.flowengine.filemanager.infrastructure.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileReadingRecord;
import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileReadingRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileReadingRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileReadingRecordPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** FileReadingRecordRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class FileReadingRecordRepositoryImpl implements FileReadingRecordRepository {

    private final org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileReadingRecordMapper readingRecordMapper;

    @Override
    public FileReadingRecord save(FileReadingRecord record) {
        FeFileReadingRecordPO po = BeanUtil.copyProperties(record, FeFileReadingRecordPO.class);
        readingRecordMapper.insert(po);
        return BeanUtil.copyProperties(po, FileReadingRecord.class);
    }

    @Override
    public boolean finishReading(Long id, LocalDateTime endTime) {
        FeFileReadingRecordPO po = new FeFileReadingRecordPO();
        po.setId(id);
        po.setReadEndTime(endTime);
        po.setReadStatus(FileReadingRecord.STATUS_COMPLETE);
        po.setUpdateTime(LocalDateTime.now());
        return readingRecordMapper.updateById(po) > 0;
    }

    @Override
    public FileReadingRecord selectById(Long id) {
        return BeanUtil.copyProperties(readingRecordMapper.selectById(id), FileReadingRecord.class);
    }

    @Override
    public FileReadingRecord selectUnfinishedRecord(String userId, Long fileId) {
        return BeanUtil.copyProperties(readingRecordMapper.selectUnfinishedRecord(userId, fileId), FileReadingRecord.class);
    }

    @Override
    public List<FileReadingRecord> selectReadingHistory(String userId, Long fileId, String fileName, String startDate, String endDate, int offset, int limit) {
        return readingRecordMapper.selectReadingHistory(userId, fileId, fileName, startDate, endDate, offset, limit).stream().map(x -> BeanUtil.copyProperties(x, FileReadingRecord.class)).toList();
    }

    @Override
    public int selectReadingHistoryCount(String userId, Long fileId, String fileName, String startDate, String endDate) {
        return readingRecordMapper.selectReadingHistoryCount(userId, fileId, fileName, startDate, endDate);
    }

    @Override
    public List<FileReadingRecord> selectByFileId(Long fileId, int offset, int limit) {
        return readingRecordMapper.selectByFileId(fileId, offset, limit).stream().map(x -> BeanUtil.copyProperties(x, FileReadingRecord.class)).toList();
    }

    @Override
    public int countByFileId(Long fileId) {
        return readingRecordMapper.countByFileId(fileId);
    }

    @Override
    public int updateReadStatus(Long id, String status) {
        return readingRecordMapper.updateReadStatus(id, status);
    }

    @Override
    public int deleteById(Long id) {
        return readingRecordMapper.deleteById(id);
    }

    @Override
    public Integer sumReadDurationByUserId(String userId) {
        return readingRecordMapper.sumReadDurationByUserId(userId);
    }

    @Override
    public Integer countReadFilesByUserId(String userId) {
        return readingRecordMapper.countReadFilesByUserId(userId);
    }

    @Override
    public Integer countReadTimesByFileId(Long fileId) {
        return readingRecordMapper.countReadTimesByFileId(fileId);
    }

    @Override
    public List<FileReadingRecord> selectRecentByUserId(String userId, int limit) {
        return readingRecordMapper.selectRecentByUserId(userId, limit).stream().map(x -> BeanUtil.copyProperties(x, FileReadingRecord.class)).toList();
    }

    @Override
    public List<Map<String, Object>> selectDailyReadingStats(String userId, int days) {
        return readingRecordMapper.selectDailyReadingStats(userId, days);
    }

    @Override
    public List<Map<String, Object>> selectReadingStatsByFileType(String userId) {
        return readingRecordMapper.selectReadingStatsByFileType(userId);
    }
}
