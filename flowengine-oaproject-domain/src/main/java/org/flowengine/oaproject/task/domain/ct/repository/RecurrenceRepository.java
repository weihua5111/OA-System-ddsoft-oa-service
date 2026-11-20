package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.Recurrence;

import java.time.LocalDate;
import java.util.List;

/**
 * 20261116-chenweihua：循环任务仓储（ct 重构 T0-07，last_gen_date 水位幂等）
 */
public interface RecurrenceRepository {

    Long save(Recurrence recurrence);

    /** 到期应生成且水位未覆盖的启用规则 */
    List<Recurrence> findDue(LocalDate date);

    Recurrence findByTaskId(Long taskId);
}