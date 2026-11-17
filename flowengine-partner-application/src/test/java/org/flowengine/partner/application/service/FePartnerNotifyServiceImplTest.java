package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerMessageReadAllCmd;
import org.flowengine.partner.application.cmd.PartnerMessageReadCmd;
import org.flowengine.partner.application.service.impl.FePartnerNotifyServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMessage;
import org.flowengine.partner.domain.query.FePartnerMessageQuery;
import org.flowengine.partner.domain.repository.FePartnerMessageRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 站内信应用服务契约口径测试（契约 05 卷 §5.9 专项族 notify / 附录 A.100.18，真源 demo/notify.ts）。
 * 20261116-chenweihua：钉住分页归一与默认 query、markRead null/空 ids 静默 no-op、markRead 转发 ids、
 * markAllRead 全局/指定伙伴计数文案。仓储用 Mockito mock（无 version，不做乐观锁），仅 stub 各路径实际调用方法。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerNotifyServiceImplTest {

    private final FePartnerMessageRepository messageRepo = mock(FePartnerMessageRepository.class);
    private final FePartnerNotifyServiceImpl service = new FePartnerNotifyServiceImpl(messageRepo);

    @Test
    void 分页_归一与默认query() {
        when(messageRepo.selectPage(anyInt(), anyInt(), any())).thenReturn(PageResult.of(List.of(), 0L, 1, 10));
        PageResult<FePartnerMessage> r1 = service.pageMessage(0, 0, null);
        assertNotNull(r1);
        verify(messageRepo).selectPage(eq(1), eq(10), any(FePartnerMessageQuery.class));
        service.pageMessage(-1, 9999, new FePartnerMessageQuery());
        verify(messageRepo).selectPage(eq(1), eq(500), any(FePartnerMessageQuery.class));
    }

    @Test
    void markRead_null与空ids静默noop() {
        service.markRead(null);
        service.markRead(new PartnerMessageReadCmd());
        service.markRead(new PartnerMessageReadCmd().setIds(List.of()));
        verify(messageRepo, never()).markRead(any());
    }

    @Test
    void markRead_转发ids() {
        List<Long> ids = List.of(9201L, 9202L);
        service.markRead(new PartnerMessageReadCmd().setIds(ids));
        verify(messageRepo).markRead(ids);
    }

    @Test
    void markAllRead_全局计数文案() {
        when(messageRepo.markAllRead(null)).thenReturn(13);
        assertEquals("已标记 13 条消息为已读", service.markAllRead(null));
        assertEquals("已标记 13 条消息为已读", service.markAllRead(new PartnerMessageReadAllCmd()));
        verify(messageRepo, org.mockito.Mockito.times(2)).markAllRead(null);
    }

    @Test
    void markAllRead_指定伙伴计数文案() {
        when(messageRepo.markAllRead(9001L)).thenReturn(5);
        String msg = service.markAllRead(new PartnerMessageReadAllCmd().setPartnerId(9001L));
        assertEquals("已标记 5 条消息为已读", msg);
        verify(messageRepo).markAllRead(9001L);
    }
}
