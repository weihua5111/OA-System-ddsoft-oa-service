package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.pm.mapper.PmJobRunMapper;
import org.flowengine.pm.domain.repository.PmJobRunRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** pm_job_run 仓储实现（20261128-chenweihua） */
@RequiredArgsConstructor
@Repository
public class PmJobRunRepositoryImpl implements PmJobRunRepository {

    private final PmJobRunMapper mapper;

    @Override
    public boolean claim(String jobName, LocalDate runDate) {
        return mapper.claim(IdWorker.getId(), jobName, runDate) > 0;
    }

    @Override
    public void finish(String jobName, LocalDate runDate, String status, String error) {
        mapper.finish(jobName, runDate, status, error);
    }

    @Override
    public int reset(String jobName, LocalDate runDate) {
        return mapper.reset(jobName, runDate);
    }

    @Override
    public List<Map<String, Object>> recent(LocalDate from, int limit) {
        return mapper.recent(from, limit);
    }
}
