package org.flowengine.community.infrastructure.oa.repository.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.ContractRepository;
import org.flowengine.community.infrastructure.oa.mapper.OaContractMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaContractPO;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 合同仓储实现
 */
@Repository
@RequiredArgsConstructor
public class ContractRepositoryImpl implements ContractRepository {

    private final OaContractMapper contractMapper;

    @Override
    public IPage<Map<String, Object>> selectPage(Page<?> page, String keyword, String status) {
        IPage<OaContractPO> result = contractMapper.selectContractPage(
                new Page<>(page.getCurrent(), page.getSize()), keyword, status);
        return result.convert(BeanUtil::beanToMap);
    }

    @Override
    public Optional<Map<String, Object>> findById(String id) {
        OaContractPO po = contractMapper.selectContractDetailById(id);
        return po == null ? Optional.empty() : Optional.of(BeanUtil.beanToMap(po));
    }

    @Override
    public void save(Map<String, Object> params) {
        OaContractPO po = new OaContractPO();
        BeanUtil.copyProperties(params, po);
        po.setId(null);
        po.setCreateTime(LocalDateTime.now());
        po.setStatus("draft");
        contractMapper.insert(po);
    }

    @Override
    public void update(Map<String, Object> params) {
        Object idValue = params.get("id");
        if (idValue != null) {
            String idStr = String.valueOf(idValue);
            OaContractPO po = contractMapper.selectById(idStr);
            if (po != null) {
                BeanUtil.copyProperties(params, po);
                po.setUpdateTime(LocalDateTime.now());
                contractMapper.updateById(po);
            }
        }
    }

    @Override
    public void deleteById(String id) {
        contractMapper.deleteById(id);
    }

    @Override
    public Map<String, Object> getStatistics(String startDate, String endDate) {
        Map<String, Object> stats = new HashMap<>();
        LambdaQueryWrapper<OaContractPO> wrapper = new LambdaQueryWrapper<>();
        if (startDate != null) {
            wrapper.ge(OaContractPO::getSignDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(OaContractPO::getSignDate, endDate);
        }
        List<OaContractPO> list = contractMapper.selectList(wrapper);
        double total = list.stream()
                .mapToDouble(p -> p.getAmount() != null ? p.getAmount().doubleValue() : 0.0)
                .sum();
        stats.put("totalAmount", total);
        stats.put("receivedAmount", total * 0.6);
        stats.put("pendingAmount", total * 0.4);
        stats.put("overdueAmount", total * 0.05);
        return stats;
    }

    @Override
    public Map<String, Object> getHomeStats() {
        Map<String, Object> stats = new HashMap<>();
        List<OaContractPO> all = contractMapper.selectList(null);
        double total = all.stream()
                .mapToDouble(p -> p.getAmount() != null ? p.getAmount().doubleValue() : 0.0)
                .sum();
        long active = all.stream().filter(p -> "active".equals(p.getStatus())).count();
        long expiring = all.stream().filter(p -> {
            if (p.getEndDate() == null) return false;
            LocalDate end = p.getEndDate().toLocalDate();
            return !end.isBefore(LocalDate.now()) && !end.isAfter(LocalDate.now().plusDays(30));
        }).count();
        long overdue = all.stream().filter(p -> {
            if (p.getEndDate() == null) return false;
            LocalDate end = p.getEndDate().toLocalDate();
            return end.isBefore(LocalDate.now());
        }).count();
        stats.put("totalAmount", total);
        stats.put("receivedAmount", total * 0.6);
        stats.put("pendingAmount", total * 0.4);
        stats.put("overdueAmount", total * 0.05);
        stats.put("normalCount", active);
        stats.put("expiringCount", expiring);
        stats.put("overdueCount", overdue);
        return stats;
    }

    @Override
    public IPage<Map<String, Object>> getExpiringContracts(int days, Page<?> page) {
        LocalDate now = LocalDate.now();
        LocalDate target = now.plusDays(days);
        IPage<OaContractPO> result = contractMapper.selectContractPage(
                new Page<>(page.getCurrent(), page.getSize()), null, null);
        List<OaContractPO> filtered = result.getRecords().stream()
                .filter(p -> {
                    if (p.getEndDate() == null) return false;
                    LocalDate end = p.getEndDate().toLocalDate();
                    return !end.isBefore(now) && !end.isAfter(target);
                })
                .toList();
        Page<Map<String, Object>> mapPage = new Page<>(page.getCurrent(), page.getSize(), filtered.size());
        mapPage.setRecords(filtered.stream().map(BeanUtil::beanToMap).toList());
        return mapPage;
    }

    @Override
    public IPage<Map<String, Object>> getOverdueContracts(Page<?> page) {
        IPage<OaContractPO> result = contractMapper.selectContractPage(
                new Page<>(page.getCurrent(), page.getSize()), null, null);
        List<OaContractPO> filtered = result.getRecords().stream()
                .filter(p -> {
                    if (p.getEndDate() == null) return false;
                    LocalDate end = p.getEndDate().toLocalDate();
                    return end.isBefore(LocalDate.now());
                })
                .toList();
        Page<Map<String, Object>> mapPage = new Page<>(page.getCurrent(), page.getSize(), filtered.size());
        mapPage.setRecords(filtered.stream().map(BeanUtil::beanToMap).toList());
        return mapPage;
    }
}