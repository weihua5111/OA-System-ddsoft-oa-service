package org.flowengine.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.service.domain.bo.ServicePlatformBo;
import org.flowengine.service.domain.entity.ServicePlatform;

import java.util.List;
import java.util.Map;

/**
 * 服务平台Service接口
 */
public interface IServicePlatformService {

    /**
     * 分页查询服务平台
     */
    IPage<ServicePlatform> queryPageList(ServicePlatformBo bo);

    /**
     * 查询服务平台详情
     */
    ServicePlatform queryById(Long id);

    /**
     * 新增服务平台
     */
    Long insertByBo(ServicePlatformBo bo);

    /**
     * 修改服务平台
     */
    Boolean updateByBo(ServicePlatformBo bo);

    /**
     * 删除服务平台
     */
    Boolean deleteById(Long id);

    /**
     * 发布平台
     */
    Boolean publish(Long id);

    /**
     * 获取平台统计
     */
    Map<String, Object> getStatistics(Long id);

    /**
     * 增加浏览量
     */
    void incrementViews(Long id);

    /**
     * 批量删除服务平台
     */
    Boolean deleteByIds(List<Long> ids);
}
