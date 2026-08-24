package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import java.util.Map;

/**
 * OA合同服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaContractService {

    IPage<Map<String, Object>> findContractPage(String keyword, String status, int pageNo, int pageSize);

    Map<String, Object> findContractDetail(String id);

    void createContract(Map<String, Object> params);

    void updateContract(String id, Map<String, Object> params);

    void deleteContract(String id);

    void submitContract(String id);

    Map<String, Object> getContractStatistics(String startDate, String endDate);

    Map<String, Object> getHomeStats();

    IPage<Map<String, Object>> getExpiringContracts(int days, int pageNo, int pageSize);

    IPage<Map<String, Object>> getOverdueContracts(int pageNo, int pageSize);

    void batchDeleteContracts(java.util.List<String> ids);
}
