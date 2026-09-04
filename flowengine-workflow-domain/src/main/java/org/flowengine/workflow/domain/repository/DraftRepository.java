package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.Draft;
import java.util.List;
import java.util.Optional;

/**
 * 流程草稿仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义流程草稿的数据访问接口
 */
public interface DraftRepository {

    /**
     * 保存草稿
     */
    Draft save(Draft draft);

    /**
     * 更新草稿
     */
    Draft update(Draft draft);

    /**
     * 根据ID查找草稿
     */
    Optional<Draft> findById(String id);

    /**
     * 根据发起人查找草稿列表
     */
    List<Draft> findByStarter(String starter);

    /**
     * 根据流程Key和发起人查找草稿
     */
    Optional<Draft> findByProcKeyAndStarter(String procKey, String starter);

    /**
     * 根据业务Key查找草稿
     */
    Optional<Draft> findByBusinessKey(String businessKey);

    /**
     * 删除草稿
     */
    void delete(String id);

    /**
     * 根据流程Key删除所有草稿
     */
    void deleteByProcKey(String procKey);
}
