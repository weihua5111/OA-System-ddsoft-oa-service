package org.flowengine.form.domain.repository;

import org.flowengine.form.domain.model.aggregate.AppQuickly;

import java.util.List;

/**
 * 快捷应用仓储接口
 *
 * @author 陈伟华
 */
public interface AppQuicklyRepository {

    /**
     * 查询所有快捷应用
     */
    List<AppQuickly> findAll();

    /**
     * 根据用户ID查询快捷应用
     */
    List<AppQuickly> findByUserId(String userId);

    /**
     * 根据用户ID删除所有快捷应用
     */
    int deleteAllByUserId(String userId);

    /**
     * 根据用户ID和应用ID删除
     */
    int deleteByUserIdAndAppId(String userId, String appId);

    /**
     * 检查是否存在
     */
    int countByUserIdAndAppId(String userId, String appId);

    /**
     * 保存（新增或更新）
     */
    AppQuickly save(AppQuickly quickly);
}
