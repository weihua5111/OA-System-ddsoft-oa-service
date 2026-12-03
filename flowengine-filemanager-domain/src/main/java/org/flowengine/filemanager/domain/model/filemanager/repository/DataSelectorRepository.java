package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.DataSelectorLog;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.DataSelectorUser;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** DataSelectorRepository（domain 端口）。 */
public interface DataSelectorRepository {

    DataSelectorLog selectById(Long id);
    List<DataSelectorLog> selectLogsList(Long selectorId, String queryUserId, String keyword, LocalDateTime startTime, LocalDateTime endTime, int offset, int limit);
    Integer selectLogsListCount(Long selectorId, String queryUserId, String keyword, LocalDateTime startTime, LocalDateTime endTime);
    int insert(DataSelectorLog po);
    int updateById(DataSelectorLog po);
    int deleteLogById(Long id);
    int deleteLogsBySelectorId(Long selectorId);
    int deleteOldLogs(int days);
    DataSelectorUser selectUserById(Long id);
    List<DataSelectorUser> selectBySelectorId(Long selectorId);
    DataSelectorUser selectBySelectorAndUser(Long selectorId, String userId);
    List<Long> selectSelectorsByUserId(String userId);
    int insert(DataSelectorUser po);
    int batchInsert(List<DataSelectorUser> list);
    int updateById(DataSelectorUser po);
    int deleteUserById(Long id);
    int deleteUsersBySelectorId(Long selectorId);
    int deleteBySelectorAndUser(Long selectorId, String userId);
}
