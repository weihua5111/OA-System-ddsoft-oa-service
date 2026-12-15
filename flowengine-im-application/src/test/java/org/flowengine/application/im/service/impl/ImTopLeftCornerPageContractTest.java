package org.flowengine.application.im.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.flowengine.im.domain.repository.ImTopLeftCornerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * M4 im I1 批（ADR-0006）端口纯化行为锁定：ImTopLeftCornerRepository.findByUserIdPage
 * 去 IPage/Page 后，应用层重建的 IPage 与端口泄漏时逐字段一致
 * （records/total/current/size；userId 为空仍返回空页且不触库）。
 * api 契约 R&lt;IPage&gt; 的 JSON 形状因此不变。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("im I1 左上角分页端口纯化行为锁定")
class ImTopLeftCornerPageContractTest {

    @Mock
    private ImTopLeftCornerRepository cornerRepository;

    @InjectMocks
    private ImTopLeftCornerApplicationServiceImpl service;

    @Test
    @DisplayName("getCornersPage：PageResult 重建 IPage，records/total/current/size 不变")
    void 重建IPage逐字段一致() {
        ImTopLeftCorner c1 = new ImTopLeftCorner();
        ImTopLeftCorner c2 = new ImTopLeftCorner();
        when(cornerRepository.findByUserIdPage(2, 2, 7L))
                .thenReturn(PageResult.of(List.of(c1, c2), 5L, 2, 2));

        IPage<ImTopLeftCorner> page = service.getCornersPage(7L, 2, 2);

        verify(cornerRepository).findByUserIdPage(2, 2, 7L);
        List<ImTopLeftCorner> records = page.getRecords();
        assertEquals(2, records.size());
        assertSame(c1, records.get(0));
        assertSame(c2, records.get(1));
        assertEquals(5L, page.getTotal());
        assertEquals(2L, page.getCurrent());
        assertEquals(2L, page.getSize());
    }

    @Test
    @DisplayName("getCornersPage：未登录用户仍返回空页且不触库")
    void 空用户不触库() {
        IPage<ImTopLeftCorner> page = service.getCornersPage(null, 1, 10);
        assertEquals(0L, page.getTotal());
        assertEquals(1L, page.getCurrent());
        assertEquals(10L, page.getSize());
        verifyNoInteractions(cornerRepository);
    }
}
