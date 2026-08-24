package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;
import java.util.Map;

/**
 * OA 任务 Mapper Delegate 接口（Infrastructure 层版本）。
 *
 * <p>20260706-陈伟华-重大修复：community-application 模块的
 * {@code OaTaskService.OaTaskMapperDelegate} 内部接口与本接口方法签名一一对应。
 * 由于基础设施层不能依赖 application 层，本接口在基础设施包重新声明，
 * application 层的 OaTaskServiceImpl 通过 {@code @Qualifier} 显式注入。
 *
 * @author 陈伟华
 */
public interface OaTaskMapperDelegateAdapter {

    IPage<Map<String, Object>> selectTaskPage(Page<?> page, String keyword, Integer status,
            Integer priority, String joinType, List<String> searchUsers,
            String nodeId, String projectId, String userId);

    Map<String, Object> selectTaskDetailById(String id);

    Map<String, Object> selectTaskCountStat(String userId, String searchType, Integer priority,
            String joinType, String title, List<String> searchUsers);

    String selectTaskSerialNo();

    String insertTask(Map<String, Object> data);

    void updateTask(Map<String, Object> data);

    void deleteTaskByLogic(String id);

    void updateTaskStatus(String id, Integer status);
}