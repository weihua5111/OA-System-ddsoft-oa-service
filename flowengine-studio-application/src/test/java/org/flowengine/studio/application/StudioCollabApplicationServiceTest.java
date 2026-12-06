package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 协作服务：删项目时的清理与内存态失效。
 *
 * 协作这四张表原先不在删项目的级联范围里。补清理时发现真正难的不是
 * 删库，而是内存态会把数据写回来 —— op 落库是异步单线程队列、整页压实由定时器触发，
 * 两者都可能排在删除之后才执行；还开着的客户端也会在握手时重新 loadRoom 把房间复活。
 * 所以清理必须让「这个项目已经没了」这件事对落库与开房都可见。
 *
 * 2026-12-06 F1 清欠：持久化改经 {@link StudioCollabRepository} 端口，
 * 断言对象从 5 个 Mapper 提升为协作域持久化语义（四表清理契约不变）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioCollabApplicationServiceTest {

    @Mock
    private StudioCollabRepository collabRepository;

    @Mock
    private StudioPageRepository pageRepository;

    /** 压实写库后要失效预览包缓存，构造器多了一个依赖 */
    @Mock
    private StudioPreviewCacheInvalidator previewCacheInvalidator;

    @InjectMocks
    private StudioCollabApplicationService service;

    @Test
    void deleteProjectDataClearsAllFourTables() {
        service.deleteProjectData("55");

        // op 与快照没有 del_flag 列，只能物理删；成员与分享按 del_flag 逻辑删
        verify(collabRepository).deleteOpsByProject("55");
        verify(collabRepository).deleteSnapshotsByProject("55");
        verify(collabRepository).logicalDeleteMembersByProject("55");
        verify(collabRepository).logicalDeleteSharesByProject("55");
    }

    @Test
    void deleteProjectDataIgnoresBlankId() {
        service.deleteProjectData(null);
        service.deleteProjectData("  ");

        verifyNoInteractions(collabRepository, pageRepository);
    }

    @Test
    void openRoomRefusesAfterProjectDeleted() {
        service.deleteProjectData("55");

        // 不重新 loadRoom：库里已清空，开房只会得到一个空房间，
        // 随后客户端的每个 op 又会往已删项目里写数据
        assertThrows(ServiceException.class, () -> service.openRoom("55", null));
    }
}
