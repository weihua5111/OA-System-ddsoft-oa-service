package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.CheckRecord;

import java.util.Collection;
import java.util.List;

/**
 * ct_check_record 仓储接口（ct 重构 T0-02，应用层只依赖本接口）
 */
public interface CheckRecordRepository {

    /** 保存（id 空=新增，否则更新）；返回主键 */
    Long save(CheckRecord entity);

    CheckRecord findById(Long id);

    List<CheckRecord> findByIds(Collection<Long> ids);

    int deleteByIds(Collection<Long> ids);

    List<CheckRecord> findByTaskId(Long taskId);

    int deleteByTaskId(Long taskId);

    List<CheckRecord> findByItemId(Long checkItemId);

}
