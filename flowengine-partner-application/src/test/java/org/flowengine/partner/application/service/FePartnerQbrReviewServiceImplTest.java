package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerQbrItemCmd;
import org.flowengine.partner.application.cmd.PartnerQbrPublishCmd;
import org.flowengine.partner.application.cmd.PartnerQbrReviewCmd;
import org.flowengine.partner.application.service.impl.FePartnerQbrReviewServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.domain.entity.PartnerQbrItem;
import org.flowengine.partner.domain.query.FePartnerQbrReviewQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerQbrReviewRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 20261116-chenweihua：伙伴 QBR 季度业务评审应用服务的契约口径测试（契约 01 卷资源 qbrReview）。
 *
 * <p>钉住的关键规则：create 强制 status='draft' / items=[]（入参携带也覆盖，demo addQbr 逐字）；
 * 通用 PUT 仅枚举校验、无状态机守卫（published 可改回 draft）；item 动作按 item.id upsert
 * （存在整项替换、不存在追加，status 缺省补 open，demo saveQbrItem 逐字）；
 * publish 置 published 无守卫（demo publishQbr 逐字）；乐观锁固定文案、归属借父伙伴推导的越权守卫。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring 上下文。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerQbrReviewServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "QBR 评审不存在或已删除";
    private static final String PARTNER_NOT_FOUND_MSG = "伙伴不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private static final ObjectMapper JSON = new ObjectMapper();

    private final FakeQbrReviewRepository repo = new FakeQbrReviewRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerQbrReviewServiceImpl service = new FePartnerQbrReviewServiceImpl(repo, partnerRepo);

    // ==================== create ====================

    @Test
    void 新建_强制draft与空改进项_入参携带也覆盖() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerQbrReviewCmd cmd = baseCmd(partnerId);
            cmd.setPeriod(" 2026-Q3 ");
            cmd.setReviewDate("2026-09-30");
            cmd.setAttendees("张三、李四");
            cmd.setScore(new BigDecimal("88"));
            cmd.setSummary("季度纪要");
            cmd.setStatus("published");
            cmd.setItems(List.of(item("qi_x", "不应落库", "open")));
            Long id = service.create(cmd);

            FePartnerQbrReview saved = repo.selectById(id);
            assertEquals("draft", saved.getStatus(), "create 强制 draft，入参 published 被覆盖");
            assertEquals("[]", saved.getItems(), "create 强制空改进项，入参 items 被覆盖");
            assertEquals("2026-Q3", saved.getPeriod(), "期间去空白落库");
            assertEquals("2026-09-30", saved.getReviewDate());
            assertEquals("张三、李四", saved.getAttendees());
            assertEquals(0, new BigDecimal("88").compareTo(saved.getScore()));
            assertEquals("季度纪要", saved.getSummary());
            assertEquals(1, saved.getVersion(), "契约 A.0：新建版本号置 1");
            assertEquals("0", saved.getDelFlag());
            assertEquals("tester", saved.getCreateBy());
            assertNotNull(saved.getCreateTime());
        }
    }

    @Test
    void 新建_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("QBR 评审信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());

            PartnerQbrReviewCmd noPartner = new PartnerQbrReviewCmd();
            noPartner.setPeriod("2026-Q3");
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            PartnerQbrReviewCmd blankPeriod = new PartnerQbrReviewCmd();
            blankPeriod.setPartnerId(424242L);
            blankPeriod.setPeriod(" ");
            assertEquals("评审期间不能为空",
                    assertThrows(ServiceException.class, () -> service.create(blankPeriod)).getMessage());

            PartnerQbrReviewCmd badDate = baseCmd(424242L);
            badDate.setReviewDate("2026/09/30");
            assertEquals("评审日期格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.create(badDate)).getMessage(),
                    "日期校验先于归属守卫");

            PartnerQbrReviewCmd over = baseCmd(424242L);
            over.setScore(new BigDecimal("101"));
            assertEquals("得分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.create(over)).getMessage());

            PartnerQbrReviewCmd negative = baseCmd(424242L);
            negative.setScore(new BigDecimal("-1"));
            assertEquals("得分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.create(negative)).getMessage());
        }
    }

    @Test
    void 新建_父伙伴不存在与越权_区分文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(PARTNER_NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.create(baseCmd(424242L))).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(othersPartner)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    // ==================== update（通用 PUT） ====================

    @Test
    void 修改_缺id缺version陈旧version_固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("QBR 评审 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("QBR 评审 id 不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.update(new PartnerQbrReviewCmd())).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerQbrReviewCmd noVersion = baseCmd(partnerId);
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());

            PartnerQbrReviewCmd stale = baseCmd(partnerId);
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion(), "冲突不得改动库里的版本");
        }
    }

    @Test
    void 修改_无状态机守卫_部分字段传什么存什么() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerQbrReviewCmd seed = baseCmd(partnerId);
            seed.setReviewDate("2026-09-30");
            seed.setScore(new BigDecimal("88"));
            Long id = service.create(seed);

            PartnerQbrReviewCmd toPublished = new PartnerQbrReviewCmd();
            toPublished.setId(id);
            toPublished.setVersion(1);
            toPublished.setStatus("published");
            toPublished.setSummary("新纪要");
            toPublished.setAttendees("王五");
            service.update(toPublished);
            FePartnerQbrReview saved = repo.selectById(id);
            assertEquals("published", saved.getStatus());
            assertEquals("新纪要", saved.getSummary());
            assertEquals("王五", saved.getAttendees());
            assertEquals(0, new BigDecimal("88").compareTo(saved.getScore()), "未传字段保持原值");
            assertEquals("2026-Q3", saved.getPeriod(), "未传期间保持原值");
            assertEquals(2, saved.getVersion());

            PartnerQbrReviewCmd backToDraft = new PartnerQbrReviewCmd();
            backToDraft.setId(id);
            backToDraft.setVersion(2);
            backToDraft.setStatus("draft");
            service.update(backToDraft);
            assertEquals("draft", repo.selectById(id).getStatus(), "无状态机守卫：published 可改回 draft");
            assertEquals(3, repo.selectById(id).getVersion());

            PartnerQbrReviewCmd badStatus = new PartnerQbrReviewCmd();
            badStatus.setId(id);
            badStatus.setVersion(3);
            badStatus.setStatus("vip");
            assertEquals("评审状态取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());

            PartnerQbrReviewCmd badDate = new PartnerQbrReviewCmd();
            badDate.setId(id);
            badDate.setVersion(3);
            badDate.setReviewDate("20260930");
            assertEquals("评审日期格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.update(badDate)).getMessage());

            PartnerQbrReviewCmd badScore = new PartnerQbrReviewCmd();
            badScore.setId(id);
            badScore.setVersion(3);
            badScore.setScore(new BigDecimal("101"));
            assertEquals("得分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.update(badScore)).getMessage());
            assertEquals(3, repo.selectById(id).getVersion(), "校验失败不得改动版本");
        }
    }

    @Test
    void 修改_items整体替换_逐项校验文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerQbrReviewCmd withItems = new PartnerQbrReviewCmd();
            withItems.setId(id);
            withItems.setVersion(1);
            withItems.setItems(List.of(item("qi_a", "改进项A", "doing")));
            service.update(withItems);
            PartnerQbrItem[] savedItems = JSON.readValue(repo.selectById(id).getItems(), PartnerQbrItem[].class);
            assertEquals(1, savedItems.length);
            assertEquals("qi_a", savedItems[0].getId());
            assertEquals("doing", savedItems[0].getStatus());
            assertEquals(2, repo.selectById(id).getVersion());

            PartnerQbrReviewCmd nullItem = new PartnerQbrReviewCmd();
            nullItem.setId(id);
            nullItem.setVersion(2);
            nullItem.setItems(Arrays.asList((PartnerQbrItem) null));
            assertEquals("改进项不能为空",
                    assertThrows(ServiceException.class, () -> service.update(nullItem)).getMessage());

            PartnerQbrReviewCmd noIdItem = new PartnerQbrReviewCmd();
            noIdItem.setId(id);
            noIdItem.setVersion(2);
            noIdItem.setItems(List.of(item(" ", "无id", "open")));
            assertEquals("改进项 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(noIdItem)).getMessage());

            PartnerQbrReviewCmd badStatusItem = new PartnerQbrReviewCmd();
            badStatusItem.setId(id);
            badStatusItem.setVersion(2);
            badStatusItem.setItems(List.of(item("qi_b", "非法状态", "vip")));
            assertEquals("改进项状态取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.update(badStatusItem)).getMessage());
            assertEquals(2, repo.selectById(id).getVersion(), "校验失败不得改动版本");
            assertEquals(1, JSON.readValue(repo.selectById(id).getItems(), PartnerQbrItem[].class).length,
                    "校验失败不得改动 items");
        }
    }

    @Test
    void 修改_不存在与越权() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerQbrReviewCmd notFound = new PartnerQbrReviewCmd();
            notFound.setId(424242L);
            notFound.setVersion(1);
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.update(notFound)).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerQbrReviewCmd cmd = new PartnerQbrReviewCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== saveItem（item 动作） ====================

    @Test
    void 改进项动作_按id_upsert_存在整项替换不存在追加() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerQbrItem first = item("qi_1", "标题一", null);
            first.setDue("2026-10-31");
            service.saveItem(itemCmd(id, first));
            PartnerQbrItem[] afterFirst = JSON.readValue(repo.selectById(id).getItems(), PartnerQbrItem[].class);
            assertEquals(1, afterFirst.length);
            assertEquals("open", afterFirst[0].getStatus(), "status 缺省补 open");
            assertEquals(2, repo.selectById(id).getVersion(), "动作用存量版本命中乐观锁");

            service.saveItem(itemCmd(id, item("qi_2", "标题二", "doing")));
            PartnerQbrItem[] afterSecond = JSON.readValue(repo.selectById(id).getItems(), PartnerQbrItem[].class);
            assertEquals(2, afterSecond.length, "新 id 追加");
            assertEquals(3, repo.selectById(id).getVersion());

            PartnerQbrItem replace = item("qi_1", "标题一·改", "done");
            replace.setConclusion("已闭环验证");
            service.saveItem(itemCmd(id, replace));
            FePartnerQbrReview saved = repo.selectById(id);
            PartnerQbrItem[] afterReplace = JSON.readValue(saved.getItems(), PartnerQbrItem[].class);
            assertEquals(2, afterReplace.length, "已有 id 整项替换不追加");
            PartnerQbrItem qi1 = afterReplace[0];
            assertEquals("qi_1", qi1.getId());
            assertEquals("标题一·改", qi1.getTitle());
            assertEquals("done", qi1.getStatus());
            assertEquals("已闭环验证", qi1.getConclusion());
            assertNull(qi1.getDue(), "整项替换：旧 due 不保留");
            assertEquals("标题二", afterReplace[1].getTitle(), "其它改进项不受影响");
            assertEquals(4, saved.getVersion());
            assertEquals("tester", saved.getUpdateBy());
        }
    }

    @Test
    void 改进项动作_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("QBR 评审 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.saveItem(null)).getMessage());
            assertEquals("QBR 评审 id 不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.saveItem(new PartnerQbrItemCmd())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.saveItem(itemCmd(424242L, item("qi_1", "标题", "open")))).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            assertEquals("改进项不能为空",
                    assertThrows(ServiceException.class, () -> service.saveItem(itemCmd(id, null))).getMessage());
            assertEquals("改进项 id 不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.saveItem(itemCmd(id, item(" ", "标题", "open")))).getMessage());
            assertEquals("改进项状态取值非法：vip",
                    assertThrows(ServiceException.class,
                            () -> service.saveItem(itemCmd(id, item("qi_1", "标题", "vip")))).getMessage());
            assertEquals("请填写改进项标题",
                    assertThrows(ServiceException.class,
                            () -> service.saveItem(itemCmd(id, item("qi_1", " ", "open")))).getMessage());

            PartnerQbrItem badDue = item("qi_1", "标题", "open");
            badDue.setDue("2026/10/31");
            assertEquals("到期日格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.saveItem(itemCmd(id, badDue))).getMessage());
            assertEquals("[]", repo.selectById(id).getItems(), "守卫失败不得改动 items");
        }
    }

    @Test
    void 改进项动作_越权拒绝() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.saveItem(itemCmd(id, item("qi_1", "标题", "open"))));
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== publish（publish 动作） ====================

    @Test
    void 发布动作_无状态守卫_置published可重复() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerQbrPublishCmd cmd = new PartnerQbrPublishCmd();
            cmd.setId(id);
            service.publish(cmd);
            assertEquals("published", repo.selectById(id).getStatus());
            assertEquals(2, repo.selectById(id).getVersion());

            service.publish(cmd);
            assertEquals("published", repo.selectById(id).getStatus(), "无状态守卫：重复发布不报错");
            assertEquals(3, repo.selectById(id).getVersion());
            assertEquals("tester", repo.selectById(id).getUpdateBy());
        }
    }

    @Test
    void 发布动作_守卫与不存在与越权() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("QBR 评审 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.publish(null)).getMessage());
            assertEquals("QBR 评审 id 不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.publish(new PartnerQbrPublishCmd())).getMessage());

            PartnerQbrPublishCmd notFound = new PartnerQbrPublishCmd();
            notFound.setId(424242L);
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.publish(notFound)).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerQbrPublishCmd cmd = new PartnerQbrPublishCmd();
            cmd.setId(id);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.publish(cmd));
            assertEquals(403, ex.getCode());
        }
    }

    // ==================== detail / remove / page ====================

    @Test
    void 详情_不存在与越权() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(424242L)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(id));
            assertEquals(403, ex.getCode());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            assertEquals(id, service.detail(id).getId(), "归属人可查自己的评审");
        }
    }

    @Test
    void 删除_逻辑删除_不存在与越权整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            others = service.create(baseCmd(partnerRepo.seed(OTHER, OTHER_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的 QBR 评审",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.remove(List.of(mine, 424242L))).getMessage());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine), "整批拒绝时不得误删合法记录");

            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
            assertEquals("1", repo.raw(mine).getDelFlag(), "库里留痕 del_flag=1");
        }
    }

    @Test
    void 列表_scope收敛_空scope短路_超管不收敛() {
        Long mine = partnerRepo.seed(ME, MY_DEPT);
        Long others = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(baseCmd(mine));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(baseCmd(others));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PageResult<FePartnerQbrReview> result = service.page(1, 10, null);
            assertEquals(List.of(mine), repo.lastScopePartnerIds, "默认 mine 收敛到我的伙伴");
            assertEquals(1, result.getTotal());
            assertEquals(mine, result.getRows().get(0).getPartnerId());
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            PageResult<FePartnerQbrReview> result =
                    service.page(1, 9999, new FePartnerQbrReviewQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
            assertEquals(2, result.getTotal());
            assertEquals(500, repo.lastPageSize, "契约 00 卷：pageSize 上限 500");
        }
    }

    @Test
    void 列表_无可访问伙伴_空页且不打仓储() {
        partnerRepo.seed(ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PageResult<FePartnerQbrReview> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds, "空集合时不应调用仓储分页（避免非法 IN ()）");
        }
    }

    // ==================== 工具 ====================

    private static PartnerQbrReviewCmd baseCmd(Long partnerId) {
        PartnerQbrReviewCmd cmd = new PartnerQbrReviewCmd();
        cmd.setPartnerId(partnerId);
        cmd.setPeriod("2026-Q3");
        return cmd;
    }

    private static PartnerQbrItem item(String id, String title, String status) {
        return new PartnerQbrItem().setId(id).setTitle(title).setStatus(status);
    }

    private static PartnerQbrItemCmd itemCmd(Long qbrId, PartnerQbrItem item) {
        PartnerQbrItemCmd cmd = new PartnerQbrItemCmd();
        cmd.setQbrId(qbrId);
        cmd.setItem(item);
        return cmd;
    }

    private static MockedStatic<LoginHelper> loginAs(Long userId, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    /** 主档仓储 fake：QBR 服务只用 selectById 与 selectIdsForScope，其余方法不参与 */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            FePartner copy = new FePartner();
            copy.setId(stored.getId());
            copy.setOwnerId(stored.getOwnerId());
            copy.setDeptId(stored.getDeptId());
            copy.setDelFlag(stored.getDelFlag());
            return copy;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            List<Long> ids = new ArrayList<>();
            for (FePartner row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !Objects.equals(row.getOwnerId(), ownerId)) {
                    continue;
                }
                if (deptId != null && !Objects.equals(row.getDeptId(), deptId)) {
                    continue;
                }
                ids.add(row.getId());
            }
            return ids;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("QBR 测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("QBR 测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("QBR 测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("QBR 测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("QBR 测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("QBR 测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("QBR 测试不按归属查伙伴");
        }
    }

    /** QBR 仓储 fake：语义对齐 FePartnerQbrReviewRepositoryImpl（防御性拷贝 + 乐观锁 + 逻辑删） */
    private static final class FakeQbrReviewRepository implements FePartnerQbrReviewRepository {

        private final Map<Long, FePartnerQbrReview> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;
        int lastPageNum;
        int lastPageSize;

        @Override
        public FePartnerQbrReview selectById(Long id) {
            FePartnerQbrReview stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerQbrReview> selectPage(int pageNum, int pageSize, FePartnerQbrReviewQuery query,
                                                         List<Long> scopePartnerIds) {
            this.lastPageNum = pageNum;
            this.lastPageSize = pageSize;
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerQbrReview> alive = new ArrayList<>();
            for (FePartnerQbrReview row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(row.getPartnerId())) {
                    continue;
                }
                alive.add(copy(row));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerQbrReview entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerQbrReview entity) {
            FePartnerQbrReview stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerQbrReview next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerQbrReview stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerQbrReview> selectByPartnerId(Long partnerId) {
            List<FePartnerQbrReview> result = new ArrayList<>();
            for (FePartnerQbrReview row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    result.add(copy(row));
                }
            }
            return result;
        }

        /** 绕过 del_flag 过滤看库里原始行（逻辑删留痕断言用） */
        FePartnerQbrReview raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerQbrReview copy(FePartnerQbrReview src) {
            FePartnerQbrReview dst = new FePartnerQbrReview();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setPeriod(src.getPeriod());
            dst.setReviewDate(src.getReviewDate());
            dst.setAttendees(src.getAttendees());
            dst.setScore(src.getScore());
            dst.setStatus(src.getStatus());
            dst.setSummary(src.getSummary());
            dst.setItems(src.getItems());
            dst.setVersion(src.getVersion());
            dst.setRemark(src.getRemark());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setCreateBy(src.getCreateBy());
            dst.setCreateTime(src.getCreateTime());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}