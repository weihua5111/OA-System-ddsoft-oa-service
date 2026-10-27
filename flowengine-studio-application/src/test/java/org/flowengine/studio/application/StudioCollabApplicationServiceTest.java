package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.infrastructure.studio.mapper.StudioCollabOpMapper;
import org.flowengine.infrastructure.studio.mapper.StudioCollabSnapshotMapper;
import org.flowengine.infrastructure.studio.mapper.StudioMemberMapper;
import org.flowengine.infrastructure.studio.mapper.StudioPageMapper;
import org.flowengine.infrastructure.studio.mapper.StudioShareMapper;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioCollabOp;
import org.flowengine.studio.domain.model.entity.StudioCollabSnapshot;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.model.entity.StudioShare;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

/**
 * 协作服务：删项目时的清理与内存态失效。
 *
 * 20261002-chenweihua：协作这四张表原先不在删项目的级联范围里。补清理时发现真正难的不是
 * 删库，而是**内存态会把数据写回来** —— op 落库是异步单线程队列、整页压实由定时器触发，
 * 两者都可能排在删除之后才执行；还开着的客户端也会在握手时重新 loadRoom 把房间复活。
 * 所以清理必须让「这个项目已经没了」这件事对落库与开房都可见。
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioCollabApplicationServiceTest {

    @Mock
    private StudioCollabOpMapper opMapper;

    @Mock
    private StudioCollabSnapshotMapper snapshotMapper;

    @Mock
    private StudioMemberMapper memberMapper;

    @Mock
    private StudioShareMapper shareMapper;

    @Mock
    private StudioPageMapper pageMapper;

    /** 20261027-chenweihua：压实写库后要失效预览包缓存，构造器多了一个依赖 */
    @Mock
    private StudioPreviewCacheInvalidator previewCacheInvalidator;

    @InjectMocks
    private StudioCollabApplicationService service;

    /**
     * MyBatis-Plus 的 lambda 条件靠 TableInfo 里的列名缓存解析，而那张表是应用启动时
     * 由 MyBatis 扫注解建出来的。纯单测没有那个启动过程，直接构造 wrapper 会报
     * 「can not find lambda cache」。这里手动灌一次，是 MP 单测的标准做法；
     * 生产代码仍保持与另外 11 个仓储一致的 lambda 写法（列名有编译期校验）。
     */
    @BeforeAll
    static void initMybatisLambdaCache() {
        MapperBuilderAssistant assistant =
                new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : List.of(StudioCollabOp.class, StudioCollabSnapshot.class,
                StudioMember.class, StudioShare.class)) {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }

    @Test
    void deleteProjectDataClearsAllFourTables() {
        service.deleteProjectData("55");

        // op 与快照没有 del_flag 列，只能物理删
        verify(opMapper).delete(any());
        verify(snapshotMapper).delete(any());
        // 成员与分享按 del_flag 逻辑删
        verify(memberMapper).update(any(), any());
        verify(shareMapper).update(any(), any());
    }

    @Test
    void deleteProjectDataIgnoresBlankId() {
        service.deleteProjectData(null);
        service.deleteProjectData("  ");

        verifyNoInteractions(opMapper, snapshotMapper, memberMapper, shareMapper);
    }

    @Test
    void openRoomRefusesAfterProjectDeleted() {
        service.deleteProjectData("55");

        // 不重新 loadRoom：库里已清空，开房只会得到一个空房间，
        // 随后客户端的每个 op 又会往已删项目里写数据
        assertThrows(ServiceException.class, () -> service.openRoom("55", null));
    }
}
