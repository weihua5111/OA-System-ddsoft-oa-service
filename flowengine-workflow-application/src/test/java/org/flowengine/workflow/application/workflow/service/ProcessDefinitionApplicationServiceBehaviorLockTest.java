package org.flowengine.workflow.application.workflow.service;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.repository.DeploymentQuery;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.repository.ProcessDefinitionQuery;
import org.flowable.engine.runtime.ProcessInstanceQuery;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.workflow.dto.ModelCategoryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessDefinitionDTO;
import org.flowengine.workflow.application.workflow.vo.ProcessDefinitionVO;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.domain.repository.WfFavoriteRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.ProcessAuthority;
import org.flowengine.workflow.domain.model.subscription.WfFavorite;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessDefinitionApplicationService} 行为锁定测试（AD-002 第五批端口化先行）。
 *
 * <p>端口化前锁住现状：定义不存在/流程不存在异常文案逐字、
 * ProcInfo→DTO→VO 的 MapStruct 映射（id/status 转 String、category 等 ignore 字段恒 null）、
 * 发起权限过滤（empty-policy deny/allow、user/dept/post/role 匹配、异常按拒绝）、
 * 草稿 dedup 与 publish_pending 口径、创建人/部门名兜底、收藏标记、
 * 删除的运行中实例拦截文案。端口化只允许替换注入类型，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessDefinitionApplicationService 行为锁定")
@Tag("dev")
class ProcessDefinitionApplicationServiceBehaviorLockTest {

    private static final LocalDateTime CREATE_TIME = LocalDateTime.of(2026, 12, 1, 10, 0, 0);

    @Mock
    private RepositoryService repositoryService;
    @Mock
    private ProcessEngine processEngine;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private ProcessInstanceRepository processInstanceRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProcInfoRepository procInfoRepository;
    @Mock
    private WorkflowModelRepository workflowModelRepository;
    @Mock
    private ProcessAuthorityRepository processAuthorityRepository;
    @Mock
    private WfFavoriteRepository wfFavoriteRepository;
    @Mock
    private SysDeptRepository sysDeptRepository;
    @Mock
    private SysUserRepository sysUserRepository;

    @Mock(answer = Answers.RETURNS_SELF)
    private ProcessDefinitionQuery defQuery;
    @Mock(answer = Answers.RETURNS_SELF)
    private DeploymentQuery depQuery;
    @Mock(answer = Answers.RETURNS_SELF)
    private ProcessInstanceQuery instQuery;
    @Mock
    private RuntimeService runtimeService;

    @InjectMocks
    private ProcessDefinitionApplicationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "emptyAuthPolicy", "deny");
        lenient().when(repositoryService.createProcessDefinitionQuery()).thenReturn(defQuery);
        lenient().when(repositoryService.createDeploymentQuery()).thenReturn(depQuery);
        lenient().when(processEngine.getRuntimeService()).thenReturn(runtimeService);
        lenient().when(runtimeService.createProcessInstanceQuery()).thenReturn(instQuery);
    }

    private static ProcessDefinition def(String key, String name, String deploymentId) {
        ProcessDefinition d = org.mockito.Mockito.mock(ProcessDefinition.class);
        lenient().when(d.getKey()).thenReturn(key);
        lenient().when(d.getName()).thenReturn(name);
        lenient().when(d.getDeploymentId()).thenReturn(deploymentId);
        lenient().when(d.getVersion()).thenReturn(1);
        lenient().when(d.isSuspended()).thenReturn(false);
        return d;
    }

    private static WorkflowModel model(Long id, String modelKey, String status) {
        WorkflowModel m = WorkflowModel.builder().build();
        m.setId(id);
        m.setModelKey(modelKey);
        m.setModelName("模型" + id);
        m.setStatus(status);
        m.setLatestVersion(true);
        m.setDelFlag(0);
        m.setProcVersion(1);
        m.setCategoryId(7L);
        m.setCreateTime(CREATE_TIME);
        m.setCreateBy("1");
        m.setExternalUse(1);
        m.setDept("1,2");
        return m;
    }

    private static Category category(Long id, String name) {
        Category c = new Category();
        c.setId(id);
        c.setCategoryName(name);
        return c;
    }

    /** list() 的完整 happy-path 桩：一条已部署定义 + 对应 model + 分类 + 部门。 */
    private void givenOnePublishedDefinition() {
        ProcessDefinition d = def("mk", "流程A", "dep1");
        when(defQuery.list()).thenReturn(List.of(d));
        when(flowableEngineGateway.getDeploymentCategoryBatch(any())).thenReturn(Map.of("dep1", "mk"));
        when(workflowModelRepository.findByModelKeyIncludeDeletedBatch(any()))
                .thenReturn(List.of(model(10L, "mk", "published")));
        when(categoryRepository.findByIds(any())).thenReturn(List.of(category(7L, "分类A")));
        when(workflowModelRepository.findByIds(any())).thenReturn(List.of(model(10L, "mk", "published")));
        SysDept d1 = new SysDept();
        d1.setDeptId(1L);
        d1.setDeptName("部门A");
        SysDept d2 = new SysDept();
        d2.setDeptId(2L);
        d2.setDeptName("部门B");
        when(sysDeptRepository.findByDeptIds(anyList())).thenReturn(List.of(d1, d2));
        when(wfFavoriteRepository.findByUserIdAndStatus("1", "ACTIVE")).thenReturn(List.of());
    }

    private void givenAuthority(List<ProcessAuthority> user, List<ProcessAuthority> dept,
                                List<ProcessAuthority> post, List<ProcessAuthority> role) {
        when(processAuthorityRepository.findUserByFlowIdAndType("10", 1)).thenReturn(user);
        when(processAuthorityRepository.findDeptByFlowIdAndType("10", 1)).thenReturn(dept);
        when(processAuthorityRepository.findPostByFlowIdAndType("10", 1)).thenReturn(post);
        when(processAuthorityRepository.findRoleByFlowIdAndType("10", 1)).thenReturn(role);
    }

    private static ProcessAuthority auth(String userId, String deptId, String postId, String roleId) {
        ProcessAuthority p = new ProcessAuthority();
        p.setUserId(userId);
        p.setDeptId(deptId);
        p.setPostId(postId);
        p.setRoleId(roleId);
        return p;
    }

    @Test
    @DisplayName("getDefinition：不存在文案「流程定义不存在: 」+procId")
    void 定义不存在时文案逐字() {
        when(procInfoRepository.findByProcId("p1")).thenReturn(null);

        assertThatThrownBy(() -> service.getDefinition("p1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程定义不存在: p1");
    }

    @Test
    @DisplayName("getDefinitionByKey：不存在文案「流程不存在: 」+key")
    void 按Key定义不存在时文案逐字() {
        when(procInfoRepository.findLatestByKey("k1")).thenReturn(null);

        assertThatThrownBy(() -> service.getDefinitionByKey("k1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程不存在: k1");
    }

    @Test
    @DisplayName("getDefinition：ProcInfo→DTO→VO 映射（id 转 String、ignore 字段恒 null）")
    void 定义VO映射锁定() {
        ProcInfo po = new ProcInfo();
        po.setId(5L);
        po.setName("流程A");
        po.setVersion(2);
        po.setDescription("描述");
        po.setStatus(1);
        po.setCateid(7L);
        when(procInfoRepository.findByProcId("p1")).thenReturn(po);

        ProcessDefinitionVO vo = service.getDefinition("p1");

        assertThat(vo.getProcId()).isEqualTo("5");
        assertThat(vo.getProcName()).isEqualTo("流程A");
        assertThat(vo.getVersion()).isEqualTo(2);
        assertThat(vo.getDescription()).isEqualTo("描述");
        // category/categoryName/createTime 在 MapStruct 映射里 ignore，VO 侧恒 null
        assertThat(vo.getCateid()).isNull();
        assertThat(vo.getCategory()).isNull();
        assertThat(vo.getCreateTime()).isNull();
    }

    @Test
    @DisplayName("getDefinitionList：cateid 非空走 selectByCateid，空走 selectAllActive")
    void 定义列表分支口径() {
        ProcInfo po = new ProcInfo();
        po.setId(5L);
        po.setName("流程A");
        when(procInfoRepository.findByCateid(7L)).thenReturn(List.of(po));
        when(procInfoRepository.findAllActive()).thenReturn(List.of());

        assertThat(service.getDefinitionList(7L)).hasSize(1);
        assertThat(service.getDefinitionList(null)).isEmpty();
        verify(procInfoRepository).findByCateid(7L);
        verify(procInfoRepository).findAllActive();
    }

    @Test
    @DisplayName("getVersionsByModelId：空白/非数字/model 缺失/modelKey 缺失都返回空列表")
    void 按模型ID查版本的兜底口径() {
        assertThat(service.getVersionsByModelId(null)).isEmpty();
        assertThat(service.getVersionsByModelId("  ")).isEmpty();
        assertThat(service.getVersionsByModelId("abc")).isEmpty();
        when(workflowModelRepository.findById(9L)).thenReturn(Optional.empty());
        assertThat(service.getVersionsByModelId("9")).isEmpty();
        WorkflowModel noKey = WorkflowModel.builder().build();
        when(workflowModelRepository.findById(9L)).thenReturn(Optional.of(noKey));
        assertThat(service.getVersionsByModelId("9")).isEmpty();
    }

    @Test
    @DisplayName("getLatestDeployedVersion：未部署 version=0/deploymentId=null；已部署取 Flowable 真实版本")
    void 最新部署版本口径() {
        Map<String, Object> empty = service.getLatestDeployedVersion(null);
        assertThat(empty.get("version")).isEqualTo(0);
        assertThat(empty.get("deploymentId")).isNull();

        ProcessDefinition latest = def("mk", "流程A", "dep9");
        when(latest.getVersion()).thenReturn(3);
        when(defQuery.singleResult()).thenReturn(latest);

        Map<String, Object> result = service.getLatestDeployedVersion("mk");
        assertThat(result.get("key")).isEqualTo("mk");
        assertThat(result.get("version")).isEqualTo(3);
        assertThat(result.get("deploymentId")).isEqualTo("dep9");
    }

    @Test
    @DisplayName("getLatestDeployedVersion：引擎查询异常时回落默认值（不上抛）")
    void 最新部署版本异常兜底() {
        when(defQuery.singleResult()).thenThrow(new RuntimeException("引擎故障"));

        Map<String, Object> result = service.getLatestDeployedVersion("mk");
        assertThat(result.get("version")).isEqualTo(0);
        assertThat(result.get("deploymentId")).isNull();
    }

    @Test
    @DisplayName("list：无权限配置 + empty-policy=deny → 过滤为空；DTO 字段（id/modelKey/分类/部门/创建人）口径")
    void 发起列表默认拒绝与字段口径() {
        givenOnePublishedDefinition();
        givenAuthority(List.of(), List.of(), List.of(), List.of());
        SysUser creator = new SysUser();
        creator.setUserId(1L);
        creator.setNickName("张三");
        when(sysUserRepository.findByUserIds(anyList())).thenReturn(List.of(creator));

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);

        assertThat(page.getTotal()).isEqualTo(0);
        assertThat(page.getList()).isEmpty();
    }

    @Test
    @DisplayName("list：无权限配置 + empty-policy=allow → 放行；已部署行字段透传")
    void 发起列表历史兼容放行与字段透传() {
        ReflectionTestUtils.setField(service, "emptyAuthPolicy", "allow");
        givenOnePublishedDefinition();
        givenAuthority(List.of(), List.of(), List.of(), List.of());
        SysUser creator = new SysUser();
        creator.setUserId(1L);
        creator.setNickName("张三");
        when(sysUserRepository.findByUserIds(anyList())).thenReturn(List.of(creator));

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);

        assertThat(page.getTotal()).isEqualTo(1);
        ProcessDefinitionDTO dto = page.getList().get(0);
        assertThat(dto.getId()).isEqualTo("10");
        assertThat(dto.getKey()).isEqualTo("mk");
        assertThat(dto.getName()).isEqualTo("流程A");
        assertThat(dto.getCategory()).isEqualTo("7");
        assertThat(dto.getCategoryName()).isEqualTo("分类A");
        assertThat(dto.getStatus()).isEqualTo("published");
        assertThat(dto.getSource()).isEqualTo("flowable");
        assertThat(dto.getCreateTime()).isEqualTo(CREATE_TIME);
        assertThat(dto.getCreateBy()).isEqualTo("1");
        assertThat(dto.getExternalUse()).isEqualTo(1);
        assertThat(dto.getCollection()).isFalse();
        assertThat(dto.getDeptId()).isEqualTo("1,2");
        assertThat(dto.getDeptName()).isEqualTo("部门A, 部门B");
    }

    @Test
    @DisplayName("list：user 类权限命中当前用户 → 放行")
    void 发起权限用户匹配() {
        givenOnePublishedDefinition();
        givenAuthority(List.of(auth("1", null, null, null)), List.of(), List.of(), List.of());

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);
        assertThat(page.getTotal()).isEqualTo(1);
    }

    @Test
    @DisplayName("list：dept 类权限命中当前部门 → 放行")
    void 发起权限部门匹配() {
        givenOnePublishedDefinition();
        givenAuthority(List.of(), List.of(auth(null, "2", null, null)), List.of(), List.of());

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);
        assertThat(page.getTotal()).isEqualTo(1);
    }

    @Test
    @DisplayName("list：post 类权限经 selectPostIdsByUserId 匹配 → 放行")
    void 发起权限岗位匹配() {
        givenOnePublishedDefinition();
        givenAuthority(List.of(), List.of(), List.of(auth(null, null, "3", null)), List.of());
        when(sysUserRepository.findPostIdsByUserId(1L)).thenReturn(List.of(3L));

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);
        assertThat(page.getTotal()).isEqualTo(1);
    }

    @Test
    @DisplayName("list：role 类权限经 selectRoleIdsByUserId 匹配 → 放行")
    void 发起权限角色匹配() {
        givenOnePublishedDefinition();
        givenAuthority(List.of(), List.of(), List.of(), List.of(auth(null, null, null, "4")));
        when(sysUserRepository.findRoleIdsByUserId(1L)).thenReturn(List.of(4L));

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);
        assertThat(page.getTotal()).isEqualTo(1);
    }

    @Test
    @DisplayName("list：权限查询异常 → 按拒绝处理（不得绕过）")
    void 发起权限异常按拒绝() {
        givenOnePublishedDefinition();
        when(processAuthorityRepository.findUserByFlowIdAndType("10", 1))
                .thenThrow(new RuntimeException("权限查询故障"));

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);
        assertThat(page.getTotal()).isEqualTo(0);
    }

    @Test
    @DisplayName("list：管理员跳过权限过滤")
    void 管理员跳过权限过滤() {
        givenOnePublishedDefinition();

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, true);
        assertThat(page.getTotal()).isEqualTo(1);
    }

    @Test
    @DisplayName("list：收藏标记 collection 按 PROCESS_DEF 收藏的 procKey 命中")
    void 收藏标记口径() {
        ReflectionTestUtils.setField(service, "emptyAuthPolicy", "allow");
        givenOnePublishedDefinition();
        givenAuthority(List.of(), List.of(), List.of(), List.of());
        WfFavorite fav = new WfFavorite();
        fav.setFavoriteType("PROCESS_DEF");
        fav.setProcKey("mk");
        fav.setFavoriteTime(CREATE_TIME);
        WfFavorite other = new WfFavorite();
        other.setFavoriteType("INST");
        other.setProcKey("mk");
        when(wfFavoriteRepository.findByUserIdAndStatus("1", "ACTIVE")).thenReturn(List.of(fav, other));

        PageResult<ProcessDefinitionDTO> page = service.list(null, null, "query", null, null, 1L, 2L, false);
        assertThat(page.getList().get(0).getCollection()).isTrue();
    }

    @Test
    @DisplayName("listDrafts：delFlag=1/2 与 latestVersion=false 跳过；published 未部署→publish_pending")
    void 草稿列表过滤与状态口径() {
        ProcessDefinition deployed = def("mk-deployed", "已部署", "dep1");
        when(defQuery.listPage(0, 2000)).thenReturn(List.of(deployed));

        WorkflowModel draft = model(11L, "mk-draft", "draft");
        WorkflowModel softDeleted = model(12L, "mk-soft", "draft");
        softDeleted.setDelFlag(1);
        WorkflowModel hardDeleted = model(13L, "mk-hard", "draft");
        hardDeleted.setDelFlag(2);
        WorkflowModel historical = model(14L, "mk-hist", "draft");
        historical.setLatestVersion(false);
        WorkflowModel pending = model(15L, "mk-pending", "published");

        when(workflowModelRepository.countDraftModels(any(), any(), any())).thenReturn(5L);
        // SQL 侧已排除已部署 modelKey（excludeKeys），故 mock 结果不含 mk-deployed；
        // buildDrafts 传入 empty exclude，不做二次排除（现状口径）。
        when(workflowModelRepository.findDraftModelsPage(any(), any(), any(), org.mockito.ArgumentMatchers.eq(0), org.mockito.ArgumentMatchers.eq(5000)))
                .thenReturn(List.of(draft, softDeleted, hardDeleted, historical, pending));
        when(categoryRepository.findByIds(any())).thenReturn(List.of(category(7L, "分类A")));
        when(workflowModelRepository.findByIds(any())).thenReturn(List.of(draft, pending));
        when(sysDeptRepository.findByDeptIds(anyList())).thenReturn(List.of());
        when(sysUserRepository.findByUserIds(anyList())).thenReturn(List.of());

        PageResult<ProcessDefinitionDTO> page = service.listDrafts(null, null, null, null);

        // softDeleted/hardDeleted/historical 被内存过滤；已部署 key 由 SQL 侧排除
        assertThat(page.getList()).extracting(ProcessDefinitionDTO::getId)
                .containsExactly("11", "15");
        assertThat(page.getList().get(0).getStatus()).isEqualTo("draft");
        assertThat(page.getList().get(0).getSource()).isEqualTo("model");
        assertThat(page.getList().get(0).getCategoryName()).isEqualTo("分类A");
        assertThat(page.getList().get(1).getStatus()).isEqualTo("publish_pending");
    }

    @Test
    @DisplayName("listDrafts：createBy 剥 sys_user: 前缀批量查姓名；非数字 createBy 回退原值")
    void 草稿创建人兜底口径() {
        when(defQuery.listPage(0, 2000)).thenReturn(List.of());
        WorkflowModel m1 = model(11L, "mk1", "draft");
        m1.setCreateBy("sys_user:1");
        WorkflowModel m2 = model(12L, "mk2", "draft");
        m2.setCreateBy("system");
        when(workflowModelRepository.countDraftModels(any(), any(), any())).thenReturn(2L);
        when(workflowModelRepository.findDraftModelsPage(any(), any(), any(), org.mockito.ArgumentMatchers.eq(0), org.mockito.ArgumentMatchers.eq(5000)))
                .thenReturn(List.of(m1, m2));
        when(categoryRepository.findByIds(any())).thenReturn(List.of());
        when(workflowModelRepository.findByIds(any())).thenReturn(List.of(m1, m2));
        when(sysDeptRepository.findByDeptIds(anyList())).thenReturn(List.of());
        SysUser u = new SysUser();
        u.setUserId(1L);
        u.setNickName("张三");
        when(sysUserRepository.findByUserIds(anyList())).thenReturn(List.of(u));

        PageResult<ProcessDefinitionDTO> page = service.listDrafts(null, null, null, null);

        assertThat(page.getList().get(0).getCreatorName()).isEqualTo("张三");
        assertThat(page.getList().get(1).getCreatorName()).isEqualTo("system");
        // 只收数字型 ID 进批量查询
        verify(sysUserRepository).findByUserIds(List.of("1"));
    }

    @Test
    @DisplayName("delete：定义不存在文案「流程定义不存在: 」+id")
    void 删除定义不存在文案() {
        when(repositoryService.getProcessDefinition("d1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("d1", false))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程定义不存在: d1");
    }

    @Test
    @DisplayName("delete：非级联且有运行中实例 → 文案「流程定义有运行中的实例: N个, 无法删除」")
    void 删除运行中实例拦截文案() {
        ProcessDefinition d = def("mk", "流程A", "dep1");
        when(repositoryService.getProcessDefinition("d1")).thenReturn(d);
        when(instQuery.count()).thenReturn(2L);

        assertThatThrownBy(() -> service.delete("d1", false))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程定义有运行中的实例: 2个, 无法删除");
    }

    @Test
    @DisplayName("delete：级联删除直接 deleteDeployment(dep, true)")
    void 级联删除口径() {
        ProcessDefinition d = def("mk", "流程A", "dep1");
        when(repositoryService.getProcessDefinition("d1")).thenReturn(d);

        service.delete("d1", true);

        verify(repositoryService).deleteDeployment("dep1", true);
    }

    @Test
    @DisplayName("getById：不存在文案「流程定义不存在: 」+id")
    void 按ID定义不存在文案() {
        when(repositoryService.getProcessDefinition("d1")).thenReturn(null);

        assertThatThrownBy(() -> service.getById("d1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程定义不存在: d1");
    }

    @Test
    @DisplayName("getLatestByKey：不存在文案「流程定义不存在: key=」+key")
    void 按Key最新定义不存在文案() {
        when(defQuery.singleResult()).thenReturn(null);

        assertThatThrownBy(() -> service.getLatestByKey("k1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程定义不存在: key=k1");
    }

    @Test
    @DisplayName("getCategoryList：selectAll → ModelCategoryDTO 六字段映射")
    void 分类列表映射锁定() {
        Category c = category(7L, "分类A");
        c.setCategoryCode("CODE");
        c.setParentId("0");
        c.setSort(3);
        c.setStatus(1);
        when(categoryRepository.findAllIncludingNullDelFlag()).thenReturn(List.of(c));

        List<ModelCategoryDTO> list = service.getCategoryList();

        assertThat(list).hasSize(1);
        ModelCategoryDTO dto = list.get(0);
        assertThat(dto.getId()).isEqualTo(7L);
        assertThat(dto.getName()).isEqualTo("分类A");
        assertThat(dto.getCode()).isEqualTo("CODE");
        assertThat(dto.getParentId()).isEqualTo("0");
        assertThat(dto.getSort()).isEqualTo(3);
        assertThat(dto.getStatus()).isEqualTo(1);
    }

    @Test
    @DisplayName("getVersions：selectByKey 全版本走同一 MapStruct 映射")
    void 版本列表映射锁定() {
        ProcInfo po = new ProcInfo();
        po.setId(5L);
        po.setName("流程A");
        po.setVersion(2);
        when(procInfoRepository.findByKey("k1")).thenReturn(List.of(po));

        List<ProcessDefinitionVO> versions = service.getVersions("k1");

        assertThat(versions).hasSize(1);
        assertThat(versions.get(0).getProcId()).isEqualTo("5");
        assertThat(versions.get(0).getVersion()).isEqualTo(2);
    }
}