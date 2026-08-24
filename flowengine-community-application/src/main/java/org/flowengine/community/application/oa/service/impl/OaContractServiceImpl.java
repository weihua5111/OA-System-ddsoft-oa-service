package org.flowengine.community.application.oa.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaContractService;
import org.flowengine.community.domain.repository.oa.ContractRepository;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * OA合同服务实现
 * <p>通过 ContractRepository 防腐接口访问数据，移除对 Infrastructure Mapper/PO 的直接依赖。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaContractServiceImpl implements OaContractService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaContractServiceImpl.class);

    private final ContractRepository contractRepository;
    private final OaCacheService cacheService;

    @Override
    public IPage<Map<String, Object>> findContractPage(String keyword, String status, int pageNo, int pageSize) {
        String cacheKey = String.format("%s:%s:%d:%d", keyword, status, pageNo, pageSize);

        var cached = cacheService.getContractListFromL1(cacheKey);
        if (cached != null) {
            return (IPage<Map<String, Object>>) cached;
        }

        long start = System.currentTimeMillis();
        IPage<Map<String, Object>> page = contractRepository.selectPage(
                new Page<>(pageNo, pageSize), keyword, status);
        log.info("Contract query, cost={}ms", System.currentTimeMillis() - start);

        cacheService.setContractListToL1(cacheKey, page);
        return page;
    }

    @Override
    public Map<String, Object> findContractDetail(String id) {
        var cached = cacheService.getContractDetailFromL1(id);
        if (cached != null) {
            return (Map<String, Object>) cached;
        }

        var detail = contractRepository.findById(id).orElse(null);
        if (detail != null) {
            cacheService.setContractDetailToL1(id, detail);
        }
        return detail;
    }

    @Override
    public void createContract(Map<String, Object> params) {
        long start = System.currentTimeMillis();
        contractRepository.save(params);
        log.info("[Performance] Create contract, cost={}ms", System.currentTimeMillis() - start);
    }

    @Override
    public void updateContract(String id, Map<String, Object> params) {
        long start = System.currentTimeMillis();
        params.put("id", id);
        contractRepository.update(params);
        cacheService.evictContractDetail(id);
        log.info("[Performance] Update contract, cost={}ms", System.currentTimeMillis() - start);
    }

    @Override
    public void deleteContract(String id) {
        contractRepository.deleteById(id);
        cacheService.evictContractDetail(id);
        cacheService.evictContractListAll();
    }

    @Override
    public void submitContract(String id) {
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("status", "pending");
        contractRepository.update(params);
        cacheService.evictContractDetail(id);
        cacheService.evictContractListAll();
    }

    @Override
    public Map<String, Object> getContractStatistics(String startDate, String endDate) {
        return contractRepository.getStatistics(startDate, endDate);
    }

    @Override
    public Map<String, Object> getHomeStats() {
        return contractRepository.getHomeStats();
    }

    @Override
    public IPage<Map<String, Object>> getExpiringContracts(int days, int pageNo, int pageSize) {
        return contractRepository.getExpiringContracts(days, new Page<>(pageNo, pageSize));
    }

    @Override
    public IPage<Map<String, Object>> getOverdueContracts(int pageNo, int pageSize) {
        return contractRepository.getOverdueContracts(new Page<>(pageNo, pageSize));
    }

    @Override
    public void batchDeleteContracts(java.util.List<String> ids) {
        for (String id : ids) {
            contractRepository.deleteById(id);
            cacheService.evictContractDetail(id);
        }
        cacheService.evictContractListAll();
    }
}