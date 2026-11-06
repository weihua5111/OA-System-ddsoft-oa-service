package org.flowengine.community.application.info.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.application.info.dto.InfoArticleQueryDTO;
import org.flowengine.community.application.info.dto.InfoArticleSaveDTO;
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
import org.flowengine.community.infrastructure.info.persistence.InfoArticlePO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 信息查询口径与留痕可见性单测
 * <p>
 * 被测契约三条：
 * <ol>
 *   <li>queryType 由服务端按当前用户判定，不由请求透传 —— 否则门户接口拼一个 queryType 就能翻全站未过审文章；</li>
 *   <li>needAudit 只有内容管理员能生效 —— 否则任何登录用户都能免审把文章发上门户；</li>
 *   <li>操作日志与阅读明细只对作者本人/管理员开放 —— 分别是「谁审了什么」和「谁读过」，属第三方视角数据。</li>
 * </ol>
 * <p>
 * 登录态用 mockStatic(LoginHelper) 的「默认应答」写法（同 crm 的 CampaignApplicationServiceScopeTest）：
 * 被测代码只读 isLogin/isAdmin/isTenantAdmin 三个方法，逐方法打桩会被 STRICT_STUBS 报多余的桩。
 * <p>
 * 双 @Tag 是必须的：根 pom 的 surefire groups 取 ${profiles.active}，dev profile 默认激活，
 * 只标 local 时默认构建会把本类过滤成 0 个用例且不报错。
 *
 * @author flowengine
 * @since JDK 25
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class InfoArticleScopeGuardTest {

    private static final String ME = "2";
    private static final String OTHER_AUTHOR = "3";
    private static final String COLUMN_ID = "2118008172144648194";
    private static final long ARTICLE_ID = 2118008172144648999L;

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

    // ==================== 辅助 ====================

    /** 在指定登录态下执行动作：isLogin 恒真，isAdmin/isTenantAdmin 由参数决定 */
    private static void asLogin(boolean admin, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            switch (invocation.getMethod().getName()) {
                case "isLogin":
                    return true;
                case "isAdmin":
                case "isTenantAdmin":
                    return admin;
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    private static InfoArticleQueryDTO query(String queryType, String userId) {
        InfoArticleQueryDTO dto = new InfoArticleQueryDTO();
        dto.setQueryType(queryType);
        dto.setUserId(userId);
        return dto;
    }

    /** 跑一次分页并回传真正进入 SQL 的参数 Map */
    private Map<String, Object> capturePageParams(InfoArticleQueryDTO dto, String currentUserId, boolean admin) {
        asLogin(admin, () -> service.page(dto, currentUserId));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(articleMapper).selectArticlePage(captor.capture());
        return captor.getValue();
    }

    private static InfoArticlePO article(String userId) {
        InfoArticlePO po = new InfoArticlePO();
        po.setId(ARTICLE_ID);
        po.setUserId(userId);
        po.setArticleTitle("留痕可见性用例");
        return po;
    }

    /** 发布一份栏目合法的请求，回传真正落库的 PO */
    private InfoArticlePO capturePublished(InfoArticleSaveDTO dto, boolean admin) {
        InfoColumnVO column = new InfoColumnVO();
        column.setId(Long.valueOf(COLUMN_ID));
        column.setName("通知公告");
        column.setClassList(List.of());
        when(columnService.listColumns()).thenReturn(List.of(column));
        asLogin(admin, () -> service.publish(dto, ME, "测试用户", null));
        ArgumentCaptor<InfoArticlePO> captor = ArgumentCaptor.forClass(InfoArticlePO.class);
        verify(articleMapper).insert(captor.capture());
        return captor.getValue();
    }

    private static InfoArticleSaveDTO saveDto(String needAudit) {
        InfoArticleSaveDTO dto = new InfoArticleSaveDTO();
        dto.setArticleTitle("口径用例");
        dto.setArticleContent("<p>正文</p>");
        dto.setColumnId(COLUMN_ID);
        dto.setNeedAudit(needAudit);
        return dto;
    }

    // ==================== queryType 服务端判定 ====================

    @Test
    @DisplayName("普通用户把 queryType 传成 manage 也只能拿到门户口径")
    void manageQueryTypeFromNonAdminIsDowngradedToPortal() {
        Map<String, Object> params = capturePageParams(query("manage", null), ME, false);

        assertEquals("portal", params.get("queryType"));
        assertEquals(Boolean.TRUE, params.get("portalQuery"));
    }

    @Test
    @DisplayName("queryType=all 这种两边都不判的值一律降回门户口径")
    void unlimitedQueryTypeIsDowngradedToPortal() {
        Map<String, Object> params = capturePageParams(query("all", null), ME, false);

        assertEquals("portal", params.get("queryType"));
        assertEquals(Boolean.TRUE, params.get("portalQuery"));
    }

    @Test
    @DisplayName("管理员显式请求 manage 才拿到管理端口径（不限可见范围、可按状态筛）")
    void manageQueryTypeStaysManageForAdmin() {
        Map<String, Object> params = capturePageParams(query("manage", null), ME, true);

        assertEquals("manage", params.get("queryType"));
        assertEquals(Boolean.FALSE, params.get("portalQuery"));
    }

    @Test
    @DisplayName("查自己的文章走 mine：能看到待审，但仍受可见范围过滤")
    void ownUserIdUsesMineScopeEvenForNonAdmin() {
        Map<String, Object> params = capturePageParams(query("all", ME), ME, false);

        assertEquals("mine", params.get("queryType"));
        assertEquals(Boolean.TRUE, params.get("portalQuery"));
    }

    @Test
    @DisplayName("查别人的文章不因传了 userId 就绕开审核过滤")
    void otherUserIdStaysPortalScope() {
        Map<String, Object> params = capturePageParams(query("manage", OTHER_AUTHOR), ME, false);

        assertEquals("portal", params.get("queryType"));
    }

    // ==================== needAudit 服务端判定 ====================

    @Test
    @DisplayName("普通用户传 needAudit=0 仍然落待审，不能免审直接上门户")
    void nonAdminCannotSkipAudit() {
        InfoArticlePO stored = capturePublished(saveDto("0"), false);

        assertEquals("0", stored.getAuditStatus());
    }

    @Test
    @DisplayName("管理员传 needAudit=0 才允许免审直接通过")
    void adminCanPublishWithoutAudit() {
        InfoArticlePO stored = capturePublished(saveDto("0"), true);

        assertEquals("1", stored.getAuditStatus());
    }

    @Test
    @DisplayName("正文按富文本白名单清洗：保留排版标签，丢掉 script 执行体")
    void richTextKeepsLayoutTagsAndDropsScript() {
        InfoArticleSaveDTO dto = saveDto("1");
        dto.setArticleContent("<p>粗体<strong>重点</strong></p><script>alert(1)</script>");

        InfoArticlePO stored = capturePublished(dto, false);

        assertTrue(stored.getArticleContent().contains("<strong>重点</strong>"));
        assertFalse(stored.getArticleContent().toLowerCase().contains("script"));
    }

    // ==================== 留痕可见性 ====================

    @Test
    @DisplayName("普通用户查别人文章的阅读明细被拒，且不查库")
    void readsOfOthersArticleIsRejected() {
        when(articleMapper.selectById(anyLong())).thenReturn(article(OTHER_AUTHOR));

        asLogin(false, () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service.listReads(ARTICLE_ID, ME));
            assertTrue(ex.getMessage().contains("阅读明细"));
        });
        verify(articleMapper, never()).selectArticleReaders(anyLong());
    }

    @Test
    @DisplayName("作者本人可以查自己文章的阅读明细")
    void readsOfOwnArticleIsAllowed() {
        when(articleMapper.selectById(anyLong())).thenReturn(article(ME));
        when(articleMapper.selectArticleReaders(anyLong())).thenReturn(List.of());

        asLogin(false, () -> assertEquals(0, service.listReads(ARTICLE_ID, ME).size()));
    }

    @Test
    @DisplayName("普通用户查别人文章的操作日志同样被拒（日志里有审核意见）")
    void logsOfOthersArticleIsRejected() {
        when(articleMapper.selectById(anyLong())).thenReturn(article(OTHER_AUTHOR));

        asLogin(false, () -> assertThrows(ServiceException.class,
            () -> service.listLogs(ARTICLE_ID, ME)));
        verify(articleLogMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("管理员查他人文章的留痕放行")
    void tracesOfOthersArticleAreAllowedForAdmin() {
        when(articleMapper.selectById(anyLong())).thenReturn(article(OTHER_AUTHOR));
        when(articleMapper.selectArticleReaders(anyLong())).thenReturn(List.of());

        asLogin(true, () -> assertEquals(0, service.listReads(ARTICLE_ID, ME).size()));
    }

    @Test
    @DisplayName("文章不存在时留痕接口直接报「不存在」，不返回空列表冒充无记录")
    void tracesOfMissingArticleReportNotFound() {
        when(articleMapper.selectById(anyLong())).thenReturn(null);

        asLogin(false, () -> assertTrue(assertThrows(ServiceException.class,
            () -> service.listLogs(ARTICLE_ID, ME)).getMessage().contains("不存在")));
    }
}
