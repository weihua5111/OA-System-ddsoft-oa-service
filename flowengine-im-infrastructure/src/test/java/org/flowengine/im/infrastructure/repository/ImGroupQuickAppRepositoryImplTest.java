package org.flowengine.im.infrastructure.repository;

import org.flowengine.im.domain.model.row.ImGroupQuickApp;
import org.flowengine.infrastructure.im.mapper.ImGroupQuickAppMapper;
import org.flowengine.infrastructure.im.po.ImGroupQuickAppPO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ImGroupQuickAppRepository 端口适配器契约测试（第二十波 im9 R6-9 收编补测）。
 *
 * <p>锁定口径：适配器逐字委托同一 ImGroupQuickAppMapper，返回对象与 Mapper 返回的是
 * 同一实例（行接口零拷贝）；create() 返回可映射的 ImGroupQuickAppPO；selectBatchIds
 * 的 null 透传（改前调用方判空，改后仍由调用方判空）；insert/updateById 的强转不改变
 * MyBatis-Plus 主键回填语义。</p>
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class ImGroupQuickAppRepositoryImplTest {

    @Mock
    private ImGroupQuickAppMapper mapper;

    @InjectMocks
    private ImGroupQuickAppRepositoryImpl repository;

    private ImGroupQuickAppPO po(String quickAppId, String groupId, String appName) {
        ImGroupQuickAppPO po = new ImGroupQuickAppPO();
        po.setQuickAppId(quickAppId);
        po.setGroupId(groupId);
        po.setAppName(appName);
        return po;
    }

    @Test
    void create返回可映射的PO实例() {
        ImGroupQuickApp created = repository.create();

        assertTrue(created instanceof ImGroupQuickAppPO, "工厂必须返回 MyBatis-Plus 可映射的 PO");
    }

    @Test
    void selectEnabledByGroupId同实例透传() {
        ImGroupQuickAppPO row = po("q1", "g1", "签到");
        when(mapper.selectEnabledByGroupId("g1")).thenReturn(List.of(row));

        List<ImGroupQuickApp> apps = repository.selectEnabledByGroupId("g1");

        assertEquals(1, apps.size());
        assertSame(row, apps.get(0), "行接口零拷贝：必须返回 Mapper 的同一实例");
        verify(mapper).selectEnabledByGroupId("g1");
    }

    @Test
    void checkAppExists原样返回计数() {
        when(mapper.checkAppExists("g1", "签到")).thenReturn(2);

        assertEquals(2, repository.checkAppExists("g1", "签到"));
    }

    @Test
    void insert强转同实例委托保留主键回填() {
        ImGroupQuickAppPO app = po(null, "g1", "签到");
        when(mapper.insert(app)).thenAnswer(inv -> {
            inv.getArgument(0, ImGroupQuickAppPO.class).setQuickAppId("q7");
            return 1;
        });

        int rows = repository.insert(app);

        assertEquals(1, rows);
        assertEquals("q7", app.getQuickAppId(), "MyBatis-Plus 主键回填语义由同一实例保留");
    }

    @Test
    void selectById命中与未命中均为原实例口径() {
        ImGroupQuickAppPO row = po("q3", "g1", "投票");
        when(mapper.selectById("q1")).thenReturn(row);
        when(mapper.selectById("missing")).thenReturn(null);

        assertSame(row, repository.selectById("q1"));
        assertNull(repository.selectById("missing"));
    }

    @Test
    void updateById强转同实例委托() {
        ImGroupQuickAppPO app = po("q3", "g1", "投票");

        repository.updateById(app);

        ArgumentCaptor<ImGroupQuickAppPO> captor = ArgumentCaptor.forClass(ImGroupQuickAppPO.class);
        verify(mapper).updateById(captor.capture());
        assertSame(app, captor.getValue());
    }

    @Test
    void deleteById原样透传字符串主键() {
        when(mapper.deleteById("q1")).thenReturn(1);

        assertEquals(1, repository.deleteById("q1"));
        verify(mapper).deleteById("q1");
    }

    @Test
    void selectBatchIds保持null透传与同实例映射() {
        List<String> ids = List.of("q1", "q2");
        ImGroupQuickAppPO a = po("q1", "g1", "a");
        ImGroupQuickAppPO b = po("q2", "g1", "b");
        when(mapper.selectBatchIds(ids)).thenReturn(List.of(a, b));

        List<ImGroupQuickApp> rows = repository.selectBatchIds(ids);

        assertSame(a, rows.get(0));
        assertSame(b, rows.get(1));

        when(mapper.selectBatchIds(anyList())).thenReturn(null);
        assertNull(repository.selectBatchIds(List.of("q9")), "null 由调用方判空，适配器不吞");
    }
}
