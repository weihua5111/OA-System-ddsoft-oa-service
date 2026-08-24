package org.flowengine.workflow.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.repository.TaskRepository;
import org.flowengine.workflow.domain.service.FormDataFacade;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.domain.service.WorkflowOrchestrationDomainService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 领域服务配置
 *
 * <p>将纯Java领域服务注册为Spring Bean。
 * API层只注入Domain接口，不注入Infrastructure实现。
 *
 * @author ChenWeihua
 */
@Slf4j
@Configuration
public class DomainServiceConfiguration {

    // ==================== 领域服务 Bean 注册 ====================

    /**
     * 注册流程编排领域服务
     */
    @Bean
    @ConditionalOnMissingBean(WorkflowOrchestrationDomainService.class)
    public WorkflowOrchestrationDomainService workflowOrchestrationDomainService(
            ProcessDefinitionRepository processDefinitionRepository,
            ProcessInstanceRepository processInstanceRepository,
            TaskRepository taskRepository) {
        log.info("注册 WorkflowOrchestrationDomainService");
        return new WorkflowOrchestrationDomainService(
                processDefinitionRepository,
                processInstanceRepository,
                taskRepository);
    }

    /**
     * 注册用户解析领域服务
     */
    @Bean
    @ConditionalOnMissingBean(UserResolveDomainService.class)
    public UserResolveDomainService userResolveDomainService(
            UserResolveDomainService.SysUserFacade sysUserFacade,
            UserResolveDomainService.SysDeptFacade sysDeptFacade,
            UserResolveDomainService.SysRoleFacade sysRoleFacade,
            UserResolveDomainService.SysCcFacade sysCcFacade) {
        log.info("注册 UserResolveDomainService");
        return new UserResolveDomainService(
                sysUserFacade,
                sysDeptFacade,
                sysRoleFacade,
                sysCcFacade);
    }

    // ==================== 门面接口的适配器实现（由外部模块注入） ====================

    /**
     * 用户解析领域服务
     * 依赖 SysUserFacadeAdapter、SysDeptFacadeAdapter、SysRoleFacadeAdapter
     * 这些适配器由本配置类的 @ConditionalOnMissingBean 控制
     * 当 flowengine-workflow-api 模块中存在对应的 @Component Bean 时，会自动注入
     */
}
