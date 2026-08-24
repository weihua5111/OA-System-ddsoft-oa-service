package org.flowengine.community.domain.repository.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 合同仓储接口
 */
public interface ContractRepository {

    IPage<Map<String, Object>> selectPage(Page<?> page, String keyword, String status);

    Optional<Map<String, Object>> findById(String id);

    void save(Map<String, Object> params);

    void update(Map<String, Object> params);

    void deleteById(String id);

    Map<String, Object> getStatistics(String startDate, String endDate);

    Map<String, Object> getHomeStats();

    IPage<Map<String, Object>> getExpiringContracts(int days, Page<?> page);

    IPage<Map<String, Object>> getOverdueContracts(Page<?> page);
}