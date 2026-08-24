package org.flowengine.workflow.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.repository.TaskRepository;
import org.flowengine.workflow.domain.service.FormDataFacade;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.domain.service.WorkflowOrchestrationDomainService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 领域服务配置
 *
 * <p>将纯Java领域服务注册为Spring Bean
 * <p>
 * 配置开关：flowengine.workflow.domain.enabled（默认true）
 *
 * @author ChenWeihua
 */
@AutoConfiguration
@Slf4j
public class DomainServiceConfiguration {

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

    // ==================== 门面接口的默认实现（可通过 @Primary 或替换） ====================

    /**
     * 默认系统用户门面实现
     *
     * <p>此实现为占位符，真实实现应由外部模块提供
     * 外部模块可通过实现 UserResolveDomainService.SysUserFacade 接口并注册为Bean来替换
     */
    @Bean
    @ConditionalOnMissingBean(UserResolveDomainService.SysUserFacade.class)
    public UserResolveDomainService.SysUserFacade sysUserFacade() {
        log.warn("使用默认的SysUserFacade 实现，请实现 UserResolveDomainService.SysUserFacade 接口并注册为Bean以提供真实功能");
        return new UserResolveDomainService.SysUserFacade() {
            @Override
            public java.util.List<String> validateAndGetUsers(java.util.List<String> userIds) {
                return userIds != null ? userIds : java.util.Collections.emptyList();
            }

            @Override
            public java.util.List<String> getUsersByPositionId(String positionId) {
                return java.util.Collections.emptyList();
            }

            @Override
            public String getLeaderId(String userId) {
                return null;
            }

            @Override
            public boolean userExists(String userId) {
                return false;
            }

            @Override
            public java.util.List<String> getUsersByName(String name) {
                return java.util.Collections.emptyList();
            }

            @Override
            public String getFlowStarterByInstId(String instId) {
                return null;
            }

            @Override
            public String getUserDeptId(String userId) {
                return null;
            }
        };
    }

    /**
     * 默认系统部门门面实现
     *
     * <p>此实现为占位符，真实实现应由外部模块提供
     * 外部模块可通过实现 UserResolveDomainService.SysDeptFacade 接口并注册为Bean来替换
     */
    @Bean
    @ConditionalOnMissingBean(UserResolveDomainService.SysDeptFacade.class)
    public UserResolveDomainService.SysDeptFacade sysDeptFacade() {
        log.warn("使用默认的SysDeptFacade 实现，请实现 UserResolveDomainService.SysDeptFacade 接口并注册为Bean以提供真实功能");
        return new UserResolveDomainService.SysDeptFacade() {
            @Override
            public java.util.List<String> getUsersByDeptId(String deptId) {
                return java.util.Collections.emptyList();
            }

            @Override
            public java.util.List<String> getChildDeptIds(String deptId) {
                return java.util.Collections.singletonList(deptId);
            }

            @Override
            public String getPrimaryPerson(String deptId) {
                return null;
            }

            @Override
            public java.util.List<String> getDeputyPersons(String deptId) {
                return java.util.Collections.emptyList();
            }

            @Override
            public java.util.List<String> getReceivers(String deptId) {
                return java.util.Collections.emptyList();
            }

            @Override
            public String getParentDeptId(String deptId) {
                return null;
            }

            @Override
            public boolean deptExists(String deptId) {
                return false;
            }
        };
    }

    /**
     * 默认系统角色门面实现
     *
     * <p>此实现为占位符，真实实现应由外部模块提供
     * 外部模块可通过实现 UserResolveDomainService.SysRoleFacade 接口并注册为Bean来替换
     */
    @Bean
    @ConditionalOnMissingBean(UserResolveDomainService.SysRoleFacade.class)
    public UserResolveDomainService.SysRoleFacade sysRoleFacade() {
        log.warn("使用默认的SysRoleFacade 实现，请实现 UserResolveDomainService.SysRoleFacade 接口并注册为Bean以提供真实功能");
        return new UserResolveDomainService.SysRoleFacade() {
            @Override
            public java.util.List<String> getUsersByRoleId(String roleId) {
                return java.util.Collections.emptyList();
            }

            @Override
            public java.util.List<String> getStepSignUserIds(String instId, String stepId) {
                return java.util.Collections.emptyList();
            }

            @Override
            public java.util.List<String> getStepSignUserIdsByType(String instId, String stepId, Integer userType) {
                return java.util.Collections.emptyList();
            }

            @Override
            public java.util.Set<Integer> getStepSignUserTypes(String instId, String stepId) {
                return java.util.Collections.emptySet();
            }
        };
    }

    /**
     * 默认系统抄送门面实现（ccUser/ccSuperior 解析依赖）
     *
     * <p>20260805-P0-fix (#20)：之前 ccUser 解析在 domain 是 placeholder；
     * 此为兜底默认实现，外部模块提供 SysCcFacadeAdapter 后会覆盖。
     */
    @Bean
    @ConditionalOnMissingBean(UserResolveDomainService.SysCcFacade.class)
    public UserResolveDomainService.SysCcFacade sysCcFacade() {
        log.warn("使用默认的SysCcFacade 实现，请实现 UserResolveDomainService.SysCcFacade 接口并注册为Bean以提供真实功能");
        return (instId, stepId) -> java.util.Collections.emptyList();
    }

    /**
     * 默认表单数据门面实现
     *
     * <p>此实现为占位符，真实实现应由外部模块提供
     * 外部模块可通过实现 FormDataFacade 接口并注册为Bean来替换
     */
    @Bean
    @ConditionalOnMissingBean(FormDataFacade.class)
    public FormDataFacade formDataFacade() {
        log.warn("使用默认的FormDataFacade 实现，请实现 FormDataFacade 接口并注册为Bean以提供真实功能");
        return new FormDataFacade() {
            @Override
            public Object getFieldValue(String instId, String stepId, String fieldId) {
                return null;
            }

            @Override
            public Object getUserAttrValue(String userId, String attrName) {
                return null;
            }

            @Override
            public java.util.List<String> getUsersByDeptId(String deptId) {
                return java.util.Collections.emptyList();
            }

            @Override
            public java.util.List<String> getUsersByRoleId(String roleId) {
                return java.util.Collections.emptyList();
            }
        };
    }
}
