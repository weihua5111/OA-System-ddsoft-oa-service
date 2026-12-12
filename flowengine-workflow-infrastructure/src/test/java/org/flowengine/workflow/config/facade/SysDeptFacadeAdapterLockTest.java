package org.flowengine.workflow.config.facade;

import cn.hutool.core.lang.tree.Tree;
import org.flowengine.system.domain.vo.SysDeptVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysDeptService;
import org.flowengine.system.service.ISysUserService;
import org.flowengine.workflow.infrastructure.sys.mapper.SysDeptExtendMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysDeptExtendPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SysDeptFacadeAdapter 行为锁定（wfapi1 归位 infrastructure 前先写先绿）。
 *
 * <p>锁点：部门树 60s 缓存（二次调用不再全表扫）、子部门用户单次 IN 合并、
 * 副负责人/文员存量格式 [3]/3,4/3 兼容与非数字过滤、主负责人扩展表优先 +
 * service 兜底、parentId=0 视为无上级、异常兜底空值口径。
 * 静态缓存跨测试共享，各用例使用互不相同的 deptId 避免串扰。
 * 归位后包名一字不改，本测试随类迁往 infra 复验。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SysDeptFacadeAdapter 部门解析")
@Tag("dev")
class SysDeptFacadeAdapterLockTest {

    @Mock
    private ISysDeptService sysDeptService;
    @Mock
    private ISysUserService sysUserService;
    @Mock
    private SysDeptExtendMapper sysDeptExtendMapper;

    @InjectMocks
    private SysDeptFacadeAdapter adapter;

    private static SysDeptVo dept(Long id, Long parentId, Long leader) {
        SysDeptVo vo = new SysDeptVo();
        vo.setDeptId(id);
        vo.setParentId(parentId);
        vo.setLeader(leader);
        return vo;
    }

    private static SysUserVo user(Long id) {
        SysUserVo vo = new SysUserVo();
        vo.setUserId(id);
        return vo;
    }

    private static Tree<Long> tree(Long id) {
        Tree<Long> node = new Tree<>();
        node.setId(id);
        return node;
    }

    private static Tree<Long> treeWithChild(Long id, Tree<Long> child) {
        Tree<Long> node = tree(id);
        node.setChildren(List.of(child));
        return node;
    }

    private void stubDeptTree(Long rootId, Tree<Long> root) {
        when(sysDeptService.selectDeptList(any())).thenReturn(List.of(dept(rootId, 0L, null)));
        when(sysDeptService.buildDeptTreeSelect(anyList())).thenReturn(List.of(root));
    }

    @Test
    @DisplayName("getUsersByDeptId 非数字守卫；自身+子部门单次 IN 查询并 distinct")
    void 部门用户合并查询() {
        assertThat(adapter.getUsersByDeptId("abc")).isEmpty();
        verifyNoInteractions(sysUserService);

        stubDeptTree(9100L, treeWithChild(9100L, tree(9101L)));
        when(sysUserService.selectUserListByDeptIds(List.of(9100L, 9101L)))
                .thenReturn(List.of(user(1L), user(2L), user(1L)));
        assertThat(adapter.getUsersByDeptId("9100")).containsExactly("1", "2");
        verify(sysUserService).selectUserListByDeptIds(List.of(9100L, 9101L));
    }

    @Test
    @DisplayName("部门树 60s 缓存：二次调用不再全表扫描")
    void 部门树缓存() {
        stubDeptTree(9200L, treeWithChild(9200L, tree(9201L)));
        when(sysUserService.selectUserListByDeptIds(anyList())).thenReturn(List.of(user(1L)));
        adapter.getUsersByDeptId("9200");
        adapter.getUsersByDeptId("9200");
        verify(sysDeptService, times(1)).selectDeptList(any());
        assertThat(adapter.getChildDeptIds("9200")).containsExactly("9200", "9201");
    }

    @Test
    @DisplayName("建树异常时仅返回自身部门")
    void 建树异常兜底自身() {
        when(sysDeptService.selectDeptList(any())).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.getChildDeptIds("9300")).containsExactly("9300");
    }

    @Test
    @DisplayName("getPrimaryPerson 扩展表优先，缺失时兜底 service 的 leader")
    void 主负责人兜底链() {
        SysDeptExtendPO ext = new SysDeptExtendPO();
        ext.setLeader(100L);
        when(sysDeptExtendMapper.selectDeptExtensionById(9400L)).thenReturn(ext);
        assertThat(adapter.getPrimaryPerson("9400")).isEqualTo("100");

        when(sysDeptExtendMapper.selectDeptExtensionById(9401L)).thenReturn(null);
        when(sysDeptService.selectDeptById(9401L)).thenReturn(dept(9401L, 0L, 200L));
        assertThat(adapter.getPrimaryPerson("9401")).isEqualTo("200");

        when(sysDeptExtendMapper.selectDeptExtensionById(9402L)).thenReturn(null);
        when(sysDeptService.selectDeptById(9402L)).thenReturn(null);
        assertThat(adapter.getPrimaryPerson("9402")).isNull();

        SysDeptExtendPO noLeader = new SysDeptExtendPO();
        when(sysDeptExtendMapper.selectDeptExtensionById(9403L)).thenReturn(noLeader);
        assertThat(adapter.getPrimaryPerson("9403")).isNull();
    }

    @Test
    @DisplayName("getDeputyPersons 兼容 [3]/3,4/3 存量格式并过滤非数字片段")
    void 副负责人格式兼容() {
        SysDeptExtendPO ext = new SysDeptExtendPO();
        ext.setDeputyLeader("[3]");
        when(sysDeptExtendMapper.selectDeptExtensionById(9500L)).thenReturn(ext);
        assertThat(adapter.getDeputyPersons("9500")).containsExactly("3");

        ext.setDeputyLeader("3,4");
        assertThat(adapter.getDeputyPersons("9500")).containsExactly("3", "4");

        ext.setDeputyLeader("3, x, 5");
        assertThat(adapter.getDeputyPersons("9500")).containsExactly("3", "5");

        ext.setDeputyLeader(null);
        assertThat(adapter.getDeputyPersons("9500")).isEmpty();
    }

    @Test
    @DisplayName("getReceivers 走 clerk 列，异常兜底空集合")
    void 文员解析与异常兜底() {
        SysDeptExtendPO ext = new SysDeptExtendPO();
        ext.setClerk("[7,8]");
        when(sysDeptExtendMapper.selectDeptExtensionById(9600L)).thenReturn(ext);
        assertThat(adapter.getReceivers("9600")).containsExactly("7", "8");

        when(sysDeptExtendMapper.selectDeptExtensionById(9600L)).thenThrow(new RuntimeException("db down"));
        assertThat(adapter.getReceivers("9600")).isEmpty();
        assertThat(adapter.getDeputyPersons("9600")).isEmpty();
    }

    @Test
    @DisplayName("getParentDeptId parentId=0 视为无上级；deptExists 按查询判存在")
    void 上级部门与存在性() {
        when(sysDeptService.selectDeptById(9700L)).thenReturn(dept(9700L, 0L, null));
        assertThat(adapter.getParentDeptId("9700")).isNull();
        assertThat(adapter.deptExists("9700")).isTrue();

        when(sysDeptService.selectDeptById(9701L)).thenReturn(dept(9701L, 9700L, null));
        assertThat(adapter.getParentDeptId("9701")).isEqualTo("9700");

        when(sysDeptService.selectDeptById(9702L)).thenReturn(null);
        assertThat(adapter.getParentDeptId("9702")).isNull();
        assertThat(adapter.deptExists("9702")).isFalse();

        assertThat(adapter.getParentDeptId("abc")).isNull();
        assertThat(adapter.deptExists("abc")).isFalse();
    }
}