package org.flowengine.form.domain.service;

import java.util.List;
import java.util.Map;

/**
 * 快捷应用服务接口
 * 定义快捷应用相关的业务用例
 *
 * @author 陈伟华
 */
public interface AppQuicklyService {

    /**
     * 查询当前用户的快捷应用列表
     */
    List<Map<String, Object>> findList(String userId);

    /**
     * 保存快捷应用
     * @return 错误信息，null表示成功
     */
    String save(Map<String, Object> data, String userId);

    /**
     * 根据用户ID和应用ID删除
     */
    void deleteByUserIdAndAppId(String userId, String appId);
}
