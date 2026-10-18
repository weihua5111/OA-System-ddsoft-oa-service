package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
// 20261018-chenweihua：原先导入的是 domain 层的同名类
// org.flowengine.workflow.domain.service.WorkflowBusinessException。两者不是同一个类型，
// 全仓存在两个 @ExceptionHandler 各自认一个：
//   · WorkflowExceptionHandler        匹配 application 层 → 真 HTTP 状态码（404/403/412…）
//   · WorkflowGlobalExceptionHandler  匹配 domain 层，@ResponseStatus(OK) → HTTP 200，
//                                    业务码塞在响应体 R.fail(e.getCode(), …) 里
// 所以「流程实例不存在」在改动前是 HTTP 200 + body.code=400，与同接口的 403 不是一种响应形状：
// 前端与网关要按两套规则分支，且 body 里的 code 不同仍是一条可枚举的信号。
// 统一改用 application 层的 instanceNotFound() 后是标准 404，响应形状与告警语义都正确。
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 流程实例基础服务
 * 负责流程实例的基础 CRUD 操作
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceBasicService {

    private final ProcessInstanceRepository processInstanceRepository;

    /**
     * 保存流程实例
     * 
     * @param instance 流程实例对象
     * @return 保存后的流程实例
     */
    @Transactional(rollbackFor = Exception.class)
    public ProcessInstance save(ProcessInstance instance) {
        log.debug("保存流程实例: instId={}", instance.getId());
        return processInstanceRepository.save(instance);
    }

    /**
     * 更新流程实例
     * 
     * @param instance 流程实例对象
     * @return 更新后的流程实例
     */
    @Transactional(rollbackFor = Exception.class)
    public ProcessInstance update(ProcessInstance instance) {
        log.debug("更新流程实例: instId={}", instance.getId());
        return processInstanceRepository.update(instance);
    }

    /**
     * 删除流程实例（逻辑删除）
     * 
     * @param id 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) {
        log.debug("删除流程实例: id={}", id);
        ProcessInstance instance = processInstanceRepository.findById(id)
                .orElseThrow(() -> WorkflowBusinessException.instanceNotFound(id));
        
        // 标记删除状态
        instance.setStatus(ProcessInstance.STATUS_CANCELLED);
        instance.setEndTime(LocalDateTime.now());
        processInstanceRepository.update(instance);
        
        log.debug("删除流程实例成功: id={}", id);
    }

    /**
     * 根据 ID 获取流程实例
     * 
     * @param id 流程实例ID
     * @return 流程实例对象
     */
    public ProcessInstance getById(String id) {
        log.debug("获取流程实例: id={}", id);
        return processInstanceRepository.findById(id)
                .orElseThrow(() -> WorkflowBusinessException.instanceNotFound(id));
    }

    /**
     * 根据 ID 获取流程实例（可选返回）
     * 
     * @param id 流程实例ID
     * @return 流程实例对象，不存在时返回空
     */
    public Optional<ProcessInstance> findById(String id) {
        log.debug("获取流程实例（可选）: id={}", id);
        return processInstanceRepository.findById(id);
    }

    /**
     * 判断流程实例是否存在
     * 
     * @param id 流程实例ID
     * @return 存在返回 true，否则返回 false
     */
    public boolean exists(String id) {
        log.debug("判断流程实例是否存在: id={}", id);
        return processInstanceRepository.findById(id).isPresent();
    }

    /**
     * 根据 ID 获取流程实例并转换为 VO
     * 
     * @param id 流程实例ID
     * @return 流程实例 VO
     */
    public org.flowengine.workflow.application.workflow.vo.InstInfoVO getByIdAsVO(String id) {
        log.debug("获取流程实例 VO: id={}", id);
        ProcessInstance instance = processInstanceRepository.findById(id)
                .orElseThrow(() -> WorkflowBusinessException.instanceNotFound(id));
        return org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter.INSTANCE
                .toInstInfoVOFromDomain(instance);
    }
}
