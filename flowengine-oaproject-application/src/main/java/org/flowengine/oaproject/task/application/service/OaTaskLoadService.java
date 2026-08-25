package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskLoadVO;

import java.util.List;

/**
 * 资源负载统计服务（B-P2-05，人力负载热力图）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskLoadService {

    /**
     * 按负责人聚合活跃任务负载。
     *
     * @param projectId 项目过滤（可空）
     * @param deptId    部门过滤（可空）
     */
    List<OaTaskLoadVO> load(Long projectId, Long deptId);
}