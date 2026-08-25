package org.flowengine.market.application.hhy.service;

import org.flowengine.market.infrastructure.persistence.ProcessTemplatePO;

import java.util.List;

/**
 * 流程模板服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProcessTemplateService {

    /**
     * 分页查询流程模板列表
     */
    List<ProcessTemplatePO> findProcessPage(String keyword, String category, int pageNo, int pageSize);

    /**
     * 查询流程模板详情
     */
    ProcessTemplatePO findProcessDetail(String id);

    /**
     * 创建流程模板
     */
    String createProcess(ProcessTemplatePO process);

    /**
     * 更新流程模板
     */
    void updateProcess(String id, ProcessTemplatePO process);

    /**
     * 删除流程模板
     */
    void deleteProcess(String id);
}
