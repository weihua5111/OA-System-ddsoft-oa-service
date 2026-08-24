package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.IpWhitelist;

import java.util.List;

/**
 * IP白名单/黑名单服务接口
 */
public interface IpWhitelistService {

    /**
     * 获取所有IP规则
     */
    List<IpWhitelist> list();

    /**
     * 根据规则类型获取
     */
    List<IpWhitelist> listByRuleType(String ruleType);

    /**
     * 查询已启用的规则
     */
    List<IpWhitelist> listEnabled();

    /**
     * 查询所有白名单
     */
    List<IpWhitelist> listWhitelist();

    /**
     * 查询所有黑名单
     */
    List<IpWhitelist> listBlacklist();

    /**
     * 根据ID获取
     */
    IpWhitelist getById(Long id);

    /**
     * 保存（新增或更新）
     */
    boolean save(IpWhitelist entity);

    /**
     * 删除
     */
    boolean deleteById(Long id);

    /**
     * 启用
     */
    boolean enable(Long id);

    /**
     * 禁用
     */
    boolean disable(Long id);

    /**
     * 检查IP是否允许访问
     */
    boolean isIpAllowed(String ip);

    /**
     * 增加失败次数（用于安全防护）
     */
    boolean incrementFailCount(Long id);

    /**
     * 重置失败次数
     */
    boolean resetFailCount(Long id);
}
