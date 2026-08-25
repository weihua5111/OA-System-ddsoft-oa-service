package org.flowengine.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.service.domain.bo.ServiceTopicsBo;
import org.flowengine.service.domain.entity.ServiceTopics;
import org.flowengine.service.domain.vo.ServiceTopicsVo;

import java.util.List;

/**
 * 服务专题Service接口
 */
public interface IServiceTopicsService extends IService<ServiceTopics> {

    /**
     * 分页查询服务专题
     */
    IPage<ServiceTopics> queryPageList(ServiceTopicsBo bo);

    /**
     * 查询服务专题详情
     */
    ServiceTopics queryById(Long id);

    /**
     * 新增服务专题
     */
    Boolean insertByBo(ServiceTopicsBo bo);

    /**
     * 修改服务专题
     */
    Boolean updateByBo(ServiceTopicsBo bo);

    /**
     * 删除服务专题
     */
    Boolean deleteById(Long id);

    /**
     * 首页展示(权限过滤)
     */
    List<ServiceTopics> getHomeTopics(Long userId, Long deptId);

    /**
     * 添加用户权限
     */
    Boolean addUserPermission(ServiceTopicsBo bo);

    /**
     * 添加部门权限
     */
    Boolean addDeptPermission(ServiceTopicsBo bo);

    /**
     * 添加角色权限
     */
    Boolean addRolePermission(ServiceTopicsBo bo);

    /**
     * 批量删除服务专题
     */
    Boolean deleteByIds(List<Long> ids);
}
