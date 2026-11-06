package org.flowengine.community.application.info.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.InfoArticleSaveDTO;
import org.flowengine.community.application.info.dto.InfoClassVO;
import org.flowengine.community.application.info.dto.InfoColumnVO;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.flowengine.community.infrastructure.info.mapper.InfoAppClassifyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleCollectionMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleLikeMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleLogMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyContentMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoArticleReplyMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoClassMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoColumnMapper;
import org.flowengine.community.infrastructure.info.mapper.InfoNoticeMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoArticleLogPO;
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 发布/编辑的栏目口径单测
 * <p>
 * 被测契约：文章的 column_id 必须是信息系统配置【新建文章栏目配置】里的栏目，class_id 若填则必须属于该栏目。
 * 之所以在写入口拦：配置外的 column_id 在门户导航、栏目角标、栏目分布统计三处都按配置匹配，
 * 文章只会出现在「全部」列表里，点任何栏目都找不到（库里实测过 6 条这种行），且不留任何报错线索。
 * <p>
 * 双 @Tag 是必须的：根 pom 的 surefire groups 取 ${profiles.active}，而 dev profile 是 activeByDefault，
 * 只标 local 时默认构建会把本类过滤成 0 个用例且不报错。
 *
 * @author flowengine
 * @since JDK 25
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class InfoArticleColumnScopeTest {

    private static final String AUTHOR = "1";
    /** 配置里的栏目（通知公告）与其下的分类（营销公告），取库里真实的 19 位雪花 id 形态 */
    private static final String COLUMN_ID = "2118008172144648194";
    private static final String SUB_ID = "2118024625954738178";
    /** 配置里没有的栏目 id */
    private static final String OTHER_COLUMN_ID = "2118008392186224999";

    @Mock
    private InfoArticleMapper articleMapper;
    @Mock
    private InfoColumnMapper columnMapper;
    @Mock
    private InfoClassMapper classMapper;
    @Mock
    private InfoArticleLikeMapper likeMapper;
    @Mock
    private InfoArticleCollectionMapper collectionMapper;
    @Mock
    private InfoArticleReplyMapper replyMapper;
    @Mock
    private InfoArticleReplyContentMapper replyContentMapper;
    @Mock
    private InfoNoticeMapper noticeMapper;
    @Mock
    private InfoArticleLogMapper articleLogMapper;
    @Mock
    private InfoColumnService columnService;
    @Mock
    private InfoAppClassifyMapper appClassifyMapper;

    private InfoArticleServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new InfoArticleServiceImpl(articleMapper, columnMapper, classMapper, likeMapper,
            collectionMapper, replyMapper, replyContentMapper, noticeMapper, articleLogMapper,
            columnService, appClassifyMapper);
    }

    /** 配置树：一个带子栏目的栏目 + 一个不带子栏目的栏目，覆盖 classId 选填的两种父节点 */
    private void givenConfig() {
        InfoClassVO sub = new InfoClassVO();
        sub.setId(Long.valueOf(SUB_ID));
        sub.setColumnId(Long.valueOf(COLUMN_ID));
        sub.setName("营销公告");

        InfoColumnVO column = new InfoColumnVO();
        column.setId(Long.valueOf(COLUMN_ID));
        column.setName("通知公告");
        column.setClassList(List.of(sub));

        InfoColumnVO plain = new InfoColumnVO();
        plain.setId(Long.valueOf(OTHER_COLUMN_ID));
        plain.setName("内部新闻");
        plain.setClassList(List.of());

        when(columnService.listColumns()).thenReturn(List.of(column, plain));
    }

    private static InfoArticleSaveDTO dto(String columnId, String classId) {
        InfoArticleSaveDTO dto = new InfoArticleSaveDTO();
        dto.setArticleTitle("栏目口径用例");
        dto.setArticleContent("content");
        dto.setColumnId(columnId);
        dto.setClassId(classId);
        dto.setNeedAudit("0");
        return dto;
    }

    @Test
    @DisplayName("未选栏目：拒绝发布，且不落库")
    void publishWithoutColumnIsRejected() {
        givenConfig();

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.publish(dto(null, null), AUTHOR, "作者", null));

        assertEquals("请选择发布栏目", ex.getMessage());
        verify(articleMapper, never()).insert(any(InfoArticlePO.class));
    }

    @Test
    @DisplayName("栏目只填了空格：按未选处理（历史脏值不该靠数据库默认值放过）")
    void publishWithBlankColumnIsRejected() {
        givenConfig();

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.publish(dto("   ", null), AUTHOR, "作者", null));

        assertEquals("请选择发布栏目", ex.getMessage());
        verify(articleMapper, never()).insert(any(InfoArticlePO.class));
    }

    @Test
    @DisplayName("栏目不在配置里：拒绝并说明是配置范围问题，而不是笼统的「参数错误」")
    void publishWithColumnOutsideConfigIsRejected() {
        givenConfig();
        // 2118008172144648195 与配置里的栏目仅末位之差，用来确认是精确匹配而非前缀匹配
        String unconfigured = COLUMN_ID.substring(0, COLUMN_ID.length() - 1) + "5";

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.publish(dto(unconfigured, null), AUTHOR, "作者", null));

        assertTrue(ex.getMessage().contains("不在发布栏目配置范围内"), ex.getMessage());
        verify(articleMapper, never()).insert(any(InfoArticlePO.class));
    }

    @Test
    @DisplayName("配置为空：拒绝发布并指向配置页（不回退遗留 info_column）")
    void publishWithoutAnyConfigIsRejected() {
        when(columnService.listColumns()).thenReturn(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.publish(dto(COLUMN_ID, null), AUTHOR, "作者", null));

        assertTrue(ex.getMessage().contains("新建文章栏目配置"), ex.getMessage());
        verify(articleMapper, never()).insert(any(InfoArticlePO.class));
    }

    @Test
    @DisplayName("配置里的栏目且不带分类：放行，column_id 原样落库")
    void publishWithConfiguredColumnPasses() {
        givenConfig();

        service.publish(dto(COLUMN_ID, null), AUTHOR, "作者", null);

        ArgumentCaptor<InfoArticlePO> captor = ArgumentCaptor.forClass(InfoArticlePO.class);
        verify(articleMapper).insert(captor.capture());
        assertEquals(COLUMN_ID, captor.getValue().getColumnId());
        verify(articleLogMapper).insert(any(InfoArticleLogPO.class));
    }

    @Test
    @DisplayName("分类属于所选栏目：放行")
    void publishWithClassOfSameColumnPasses() {
        givenConfig();

        service.publish(dto(COLUMN_ID, SUB_ID), AUTHOR, "作者", null);

        ArgumentCaptor<InfoArticlePO> captor = ArgumentCaptor.forClass(InfoArticlePO.class);
        verify(articleMapper).insert(captor.capture());
        assertEquals(SUB_ID, captor.getValue().getClassId());
    }

    @Test
    @DisplayName("分类挂在别的栏目下：拒绝（否则按栏目筛选时它归不进父栏目）")
    void publishWithClassOfOtherColumnIsRejected() {
        givenConfig();

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.publish(dto(OTHER_COLUMN_ID, SUB_ID), AUTHOR, "作者", null));

        assertTrue(ex.getMessage().contains("不属于栏目"), ex.getMessage());
        verify(articleMapper, never()).insert(any(InfoArticlePO.class));
    }

    @Test
    @DisplayName("编辑时清空栏目：拒绝且不落更新")
    void updateWithoutColumnIsRejected() {
        givenConfig();
        InfoArticlePO old = new InfoArticlePO();
        old.setId(1L);
        old.setUserId(AUTHOR);
        old.setColumnId(COLUMN_ID);
        when(articleMapper.selectById(1L)).thenReturn(old);
        InfoArticleSaveDTO dto = dto("", null);
        dto.setId(1L);

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.update(dto, AUTHOR, "作者"));

        assertEquals("请选择发布栏目", ex.getMessage());
        verify(articleMapper, never()).updateById(any(InfoArticlePO.class));
    }

    @Test
    @DisplayName("编辑换到配置内的另一个栏目：放行")
    void updateToAnotherConfiguredColumnPasses() {
        givenConfig();
        InfoArticlePO old = new InfoArticlePO();
        old.setId(1L);
        old.setUserId(AUTHOR);
        old.setColumnId(COLUMN_ID);
        when(articleMapper.selectById(1L)).thenReturn(old);
        InfoArticleSaveDTO dto = dto(OTHER_COLUMN_ID, null);
        dto.setId(1L);

        service.update(dto, AUTHOR, "作者");

        ArgumentCaptor<InfoArticlePO> captor = ArgumentCaptor.forClass(InfoArticlePO.class);
        verify(articleMapper).updateById(captor.capture());
        assertEquals(OTHER_COLUMN_ID, captor.getValue().getColumnId());
    }
}
