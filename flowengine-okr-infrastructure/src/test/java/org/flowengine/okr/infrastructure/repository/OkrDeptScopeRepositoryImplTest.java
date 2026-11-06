package org.flowengine.okr.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.okr.infrastructure.mapper.OkrDeptScopeMapper;
import org.flowengine.okr.infrastructure.persistence.OkrDeptScopePO;
import org.flowengine.okr.infrastructure.repository.impl.OkrDeptScopeRepositoryImpl;
import org.flowengine.okr.infrastructure.support.OkrWrapperSqlTester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 部门只读端口测试。
 *
 * <p>20261106-chenweihua：团队下拉原先拿「部门 {id}」当名称，改成回 sys_dept 取真名之后，
 * 这里要钉住三件事，少一件都会把假名字重新放回界面：
 * ① 查询带 {@code del_flag} 过滤（已撤销部门不能出现在下拉里）；
 * ② 名称为空的行不进结果（宁缺勿造）；
 * ③ 空入参不发 SQL（团队下拉会随每次页面加载调用，不能为了一次空列表打一趟库）。
 */
@Tag("dev")
@DisplayName("OKR 部门只读端口")
class OkrDeptScopeRepositoryImplTest {

    private OkrDeptScopeMapper mapper;
    private OkrDeptScopeRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        OkrWrapperSqlTester.register(OkrDeptScopePO.class);
        mapper = mock(OkrDeptScopeMapper.class);
        repository = new OkrDeptScopeRepositoryImpl(mapper);
    }

    private OkrDeptScopePO dept(Long id, String name) {
        OkrDeptScopePO po = new OkrDeptScopePO();
        po.setDeptId(id);
        po.setDeptName(name);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<OkrDeptScopePO> capturedWrapper() {
        ArgumentCaptor<LambdaQueryWrapper<OkrDeptScopePO>> captor = ArgumentCaptor.captor();
        verify(mapper).selectList(captor.capture());
        return captor.getValue();
    }

    @Nested
    @Tag("dev")
    @DisplayName("批量取部门名")
    class MapNames {

        @Test
        @Tag("dev")
        @DisplayName("按 id 批量取回真实部门名")
        void returnsRealNames() {
            when(mapper.selectList(any())).thenReturn(List.of(dept(101L, "研发中心"), dept(102L, "交付中心")));

            Map<Long, String> names = repository.mapNames(List.of(101L, 102L));

            assertEquals("研发中心", names.get(101L));
            assertEquals("交付中心", names.get(102L));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 查询必须过滤 del_flag，已撤销部门不能进下拉")
        void filtersRevokedDept() {
            when(mapper.selectList(any())).thenReturn(List.of(dept(101L, "研发中心")));
            repository.mapNames(List.of(101L, 903L));

            LambdaQueryWrapper<OkrDeptScopePO> wrapper = capturedWrapper();
            assertTrue(wrapper.getSqlSegment().contains("del_flag"),
                    "撤销的部门要挡在 SQL 层，实际 SQL 片段：" + wrapper.getSqlSegment());
            assertTrue(wrapper.getParamNameValuePairs().containsValue("0"),
                    "del_flag 正常值是字符串 \"0\"");
        }

        @Test
        @Tag("dev")
        @DisplayName("名称为空（脏数据）的行不进结果，由调用方决定舍弃")
        void skipsBlankName() {
            when(mapper.selectList(any())).thenReturn(List.of(dept(101L, "研发中心"), dept(102L, "  ")));

            Map<Long, String> names = repository.mapNames(List.of(101L, 102L));

            assertEquals(1, names.size(), "空名称不能被当成一个可显示的团队，实际：" + names);
            assertEquals(101L, names.keySet().iterator().next());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 空入参不发 SQL")
        void emptyInputSkipsQuery() {
            // List.of 不接受 null 元素，构造「含 null 的列表」要用 Arrays.asList
            assertTrue(repository.mapNames(List.of()).isEmpty());
            assertTrue(repository.mapNames(null).isEmpty());
            assertTrue(repository.mapNames(Arrays.asList((Long) null)).isEmpty());
            verifyNoInteractions(mapper);
        }

        @Test
        @Tag("dev")
        @DisplayName("null 元素被剔除，但同批次里的有效 id 照常查")
        void filtersNullButKeepsValidIds() {
            when(mapper.selectList(any())).thenReturn(List.of(dept(101L, "研发中心")));

            Map<Long, String> names = repository.mapNames(Arrays.asList(101L, null));

            assertEquals("研发中心", names.get(101L), "混进一个 null 不该把整批查询一起废掉");
        }

        @Test
        @Tag("dev")
        @DisplayName("重复 id 只查一次，in 条件里不出现重复值")
        void deduplicatesIds() {
            when(mapper.selectList(any())).thenReturn(List.of(dept(101L, "研发中心")));
            repository.mapNames(List.of(101L, 101L, 101L));

            LambdaQueryWrapper<OkrDeptScopePO> wrapper = capturedWrapper();
            // 判据落在**真实 SQL** 上：IN 段里的占位符个数就是实际下发的元素个数。
            // 只看 paramNameValuePairs 不够——del_flag 等条件与它共用同一个 Map。
            String sql = wrapper.getSqlSegment();
            int inAt = sql.indexOf(" IN (");
            assertTrue(inAt >= 0, "SQL 片段里没有 IN，实际：" + sql);
            long placeholders = Pattern.compile("MPGENVAL\\d+")
                    .matcher(sql.substring(inAt)).results().count();
            assertEquals(1, placeholders,
                    "同一个部门 id 不该在 IN 里重复；SQL=" + sql + " params=" + wrapper.getParamNameValuePairs());
        }
    }
}
