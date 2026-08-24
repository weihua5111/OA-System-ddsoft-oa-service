package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.IpWhitelistService;
import org.flowengine.admin.domain.model.business.entity.IpWhitelist;
import org.flowengine.admin.infrastructure.business.mapper.IpWhitelistMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * IP白名单/黑名单服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IpWhitelistServiceImpl implements IpWhitelistService {

    private final IpWhitelistMapper ipWhitelistMapper;

    @Override
    public List<IpWhitelist> list() {
        return ipWhitelistMapper.selectList(null);
    }

    @Override
    public List<IpWhitelist> listByRuleType(String ruleType) {
        return ipWhitelistMapper.selectByRuleType(ruleType);
    }

    @Override
    public List<IpWhitelist> listEnabled() {
        return ipWhitelistMapper.selectEnabled();
    }

    @Override
    public List<IpWhitelist> listWhitelist() {
        return ipWhitelistMapper.selectWhitelist();
    }

    @Override
    public List<IpWhitelist> listBlacklist() {
        return ipWhitelistMapper.selectBlacklist();
    }

    @Override
    public IpWhitelist getById(Long id) {
        return ipWhitelistMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(IpWhitelist entity) {
        if (entity.getId() != null) {
            log.info("更新IP规则, id={}, ruleType={}", entity.getId(), entity.getRuleType());
            return ipWhitelistMapper.updateById(entity) > 0;
        } else {
            log.info("新增IP规则, ruleType={}, name={}", entity.getRuleType(), entity.getRuleName());
            return ipWhitelistMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除IP规则, id={}", id);
        return ipWhitelistMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        IpWhitelist entity = ipWhitelistMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsEnabled(IpWhitelist.ENABLED);
        log.info("启用IP规则, id={}", id);
        return ipWhitelistMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        IpWhitelist entity = ipWhitelistMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsEnabled(IpWhitelist.DISABLED);
        log.info("禁用IP规则, id={}", id);
        return ipWhitelistMapper.updateById(entity) > 0;
    }

    @Override
    public boolean isIpAllowed(String ip) {
        if (ip == null || ip.isEmpty()) {
            return false;
        }

        List<IpWhitelist> allRules = ipWhitelistMapper.selectEnabled();
        if (allRules.isEmpty()) {
            return true; // 无规则，默认允许
        }

        // 按优先级排序后检查
        // 黑名单优先级高于白名单（先检查黑名单）
        List<IpWhitelist> blacklist = allRules.stream()
                .filter(r -> IpWhitelist.RULE_TYPE_BLACKLIST.equals(r.getRuleType()))
                .sorted((a, b) -> b.getPriority().compareTo(a.getPriority()))
                .toList();

        List<IpWhitelist> whitelist = allRules.stream()
                .filter(r -> IpWhitelist.RULE_TYPE_WHITELIST.equals(r.getRuleType()))
                .sorted((a, b) -> b.getPriority().compareTo(a.getPriority()))
                .toList();

        // 先检查黑名单
        for (IpWhitelist rule : blacklist) {
            if (rule.matches(ip)) {
                log.debug("IP {} 匹配黑名单规则 {}", ip, rule.getRuleName());
                return false;
            }
        }

        // 再检查白名单
        for (IpWhitelist rule : whitelist) {
            if (rule.matches(ip)) {
                log.debug("IP {} 匹配白名单规则 {}", ip, rule.getRuleName());
                return true;
            }
        }

        // 无匹配规则，默认拒绝
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean incrementFailCount(Long id) {
        log.info("增加失败次数, id={}", id);
        return ipWhitelistMapper.incrementFailCount(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resetFailCount(Long id) {
        log.info("重置失败次数, id={}", id);
        return ipWhitelistMapper.resetFailCount(id) > 0;
    }
}
