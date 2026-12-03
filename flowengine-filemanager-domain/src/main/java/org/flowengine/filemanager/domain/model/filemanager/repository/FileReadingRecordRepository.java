package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileReadingRecord;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** FileReadingRecordRepository（domain 端口）。 */
public interface FileReadingRecordRepository {

    FileReadingRecord save(FileReadingRecord record);
    boolean finishReading(Long id, LocalDateTime endTime);
    FileReadingRecord selectById(Long id);
    FileReadingRecord selectUnfinishedRecord(String userId, Long fileId);
    List<FileReadingRecord> selectReadingHistory(String userId, Long fileId, String fileName, String startDate, String endDate, int offset, int limit);
    int selectReadingHistoryCount(String userId, Long fileId, String fileName, String startDate, String endDate);
    List<FileReadingRecord> selectByFileId(Long fileId, int offset, int limit);
    int countByFileId(Long fileId);
    int updateReadStatus(Long id, String status);
    int deleteById(Long id);
    Integer sumReadDurationByUserId(String userId);
    Integer countReadFilesByUserId(String userId);
    Integer countReadTimesByFileId(Long fileId);
    List<FileReadingRecord> selectRecentByUserId(String userId, int limit);
    List<Map<String, Object>> selectDailyReadingStats(String userId, int days);
    List<Map<String, Object>> selectReadingStatsByFileType(String userId);
}
