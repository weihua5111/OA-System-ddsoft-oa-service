package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.SystemWatermarkConfigBo;
import org.flowengine.app.web.domain.entity.SystemWatermarkConfig;
import org.flowengine.app.web.domain.vo.SystemWatermarkConfigVo;

import java.util.List;

/**
 * 水印配置服务接口
 */
public interface ISystemWatermarkConfigService {

    /**
     * 创建水印配置
     */
    Long create(SystemWatermarkConfigBo bo);

    /**
     * 更新水印配置
     */
    boolean update(SystemWatermarkConfigBo bo);

    /**
     * 删除水印配置
     */
    boolean delete(Long id);

    /**
     * 获取水印配置详情
     */
    SystemWatermarkConfigVo get(Long id);

    /**
     * 分页查询
     */
    List<SystemWatermarkConfigVo> queryPage(SystemWatermarkConfigBo bo);

    /**
     * 获取匹配当前用户的水印配置
     */
    SystemWatermarkConfigVo getMatched(String userId, String deptId, String roleId);

    /**
     * 保存或更新当前用户的配置
     */
    boolean saveOrUpdateForCurrentUser(SystemWatermarkConfigBo bo);

    /**
     * 获取当前用户的水印配置
     */
    SystemWatermarkConfigVo getCurrent();
}
