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
 * <p>将纯Java领域服务注册为Spring Bean。
 *
 * <p><b>20261019-本类是 {@code org.flowengine.workflow.config.DomainServiceConfiguration}
 * 这个全限定类名的唯一一份实现。</b>
 * 此前 {@code flowengine-workflow-api} 模块下存在同名同包的一份副本（71 行、{@code @Configuration}、
 * 只定义 2 个 bean）。两个 jar 各带一份同名 class，**运行时由 classpath 顺序决定加载哪一份**，
 * 而两份内容不等价：
 * <ul>
 *   <li>本文件：238 行、{@code @AutoConfiguration}、定义 <b>7 个</b> bean
 *       （workflowOrchestrationDomainService、userResolveDomainService、
 *       sysUserFacade、sysDeptFacade、sysRoleFacade、sysCcFacade、formDataFacade）</li>
 *   <li>被删的副本：只定义 2 个，<b>不含任何 facade bean</b></li>
 * </ul>
 * 一旦加载到副本，`userResolveDomainService` 的 4 个 facade 构造参数就找不到对应 bean
 * ⇒ {@code NoSuchBeanDefinitionException}，<b>启动直接失败</b>。
 * 副本自己的注释还写着「门面接口的适配器实现（由外部模块注入）…由本配置类的
 * {@code @ConditionalOnMissingBean} 控制」，但那个类里<b>一个 facade {@code @Bean} 都没有</b>——
 * 注释与代码不符。
 * <p>
 * 删除副本后行为不变（当前运行实例本就加载的是本文件，否则早就启不来），且<b>不再依赖 classpath 顺序</b>。
 * 保留 facade 定义在 domain 模块而非 api 模块：facade 是领域层的入站端口，
 * 与 {@code UserResolveDomainService} 同属 domain，放在一起才自洽。
 *
 * <p>⚠️ 原 javadoc 还写着「配置开关：flowengine.workflow.domain.enabled（默认true）」——
 * <b>本类从未声明过 {@code @ConditionalOnProperty}，该配置键全仓也不存在</b>，注释属失实，已删除。
 * 本类无条件装配，所有 bean 各自带 {@code @ConditionalOnMissingBean}，靠「先到者生效」与外部实现共存。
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
