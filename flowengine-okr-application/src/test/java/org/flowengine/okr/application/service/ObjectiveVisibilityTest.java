package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.application.support.OkrTestRelationRepos;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveCollaboratorRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 目标可见性档位测试（需求 8）。
 *
 * <p>20261110-chenweihua：本组锁死的是<b>两件事</b>，它们各自都有一种很安静的坏法：
 * <ol>
 *   <li><b>收窄档真的能盖掉既有放行</b>——若实现写成「既有口径 OR 档位受众」，
 *       private 目标照样会被同部门的人看到，界面上「仅自己可见」变成了一个装饰；</li>
 *   <li><b>叠加档不关掉管辖关系</b>——若实现写成「只看档位」，部门经理看不了下属部门的目标，
 *       等于让被管理者用一条设置屏蔽掉管理者。</li>
 * </ol>
 * 这两种坏法都不报错、不影响写路径，只有把「同部门的别人」这类前提摆出来才会暴露，
 * 所以每条用例都刻意注明「谁能看、谁不能看、为什么」。
 *
 * <p>用 {@code detail()} 作为主断言面：它是三条读路径里唯一会<b>抛异常</b>的那条，
 * 能读／不能读变成一个二值结论，比在列表里找 id 更少歧义。
 * 列表与分页只在「三条口径必须一致」那条用例里出场，因为口径分裂（列表放行、详情拦截）
 * 是这类改动最容易留下的坑。
 *
 * <p>部门世界（{@link #TREES}）：总经办 10 → 研发部 11；财务部 20 是另一棵树。
 * 三档视角分别对应「下级」「上级」「完全无关的分支」。
 */
@Tag("dev")
@DisplayName("目标可见性档位")
class ObjectiveVisibilityTest {

    private static final Long CYCLE = 100L;
    /** 新建档用的空周期（权重校验按「同级合计」算，不能和目标夹具挤在同一个周期） */
    private static final Long CYCLE_FOR_CREATE = 200L;

    private static final Long DEPT_TOP = 10L;
    private static final Long DEPT_DEV = 11L;
    private static final Long DEPT_FIN = 20L;

    /** 研发部的人（10 的下级部门） */
    private static final Long ME = 7L;
    /** 总经办的人（11 的上级部门） */
    private static final Long BOSS = 8L;
    /** 财务部的人，且是所有夹具目标的负责人——保证「不是作者」这条前提恒成立 */
    private static final Long OTHER = 9L;

    private static final Map<Long, List<Long>> TREES = Map.of(
            DEPT_TOP, List.of(DEPT_TOP, DEPT_DEV),
            DEPT_DEV, List.of(DEPT_DEV),
            DEPT_FIN, List.of(DEPT_FIN));

    private ObjectiveStub objectiveRepository;
    private CollaboratorStub collaborators;
    private OkrTestChangeRecorder trace;
    private ObjectiveApplicationService service;

    @BeforeEach
    void setUp() {
        objectiveRepository = new ObjectiveStub();
        collaborators = new CollaboratorStub();
        trace = new OkrTestChangeRecorder();
        CycleStub cycles = new CycleStub();
        cycles.store(cycle(CYCLE));
        cycles.store(cycle(CYCLE_FOR_CREATE));
        service = build(cycles, Scopes.permissive());
    }

    private FeOkrCycle cycle(Long id) {
        return new FeOkrCycle().setId(id).setCycleName("2026Q4").setStatus("active")
                .setWeekCount(13).setDelFlag("0");
    }

    private ObjectiveApplicationService build(FeOkrCycleRepository cycles, OkrDataScopeResolver resolver) {
        return new ObjectiveApplicationService(objectiveRepository, new KeyResultStub(), cycles,
                collaborators, OkrTestRelationRepos.emptyReplies(), resolver, trace.recorder());
    }

    /**
     * 造一条夹具目标并登录为「研发部的 ME」。
     *
     * <p>负责人一律是 {@link #OTHER}、创建人不设置，这样「作者恒可读」那条分支
     * 不会替别的断言兜底——每条用例只有在自己声明了作者身份时才走那条路。
     */
    private Long givenDeptDev(String visibility) {
        return given(visibility, DEPT_DEV, OTHER);
    }

    /** 造一条挂在财务部（与研发部不同树）的目标 */
    private Long givenDeptFin(String visibility) {
        return given(visibility, DEPT_FIN, OTHER);
    }

    private Long given(String visibility, Long deptId, Long ownerId) {
        FeOkrObjective o = new FeOkrObjective().setCycleId(CYCLE).setTitle("O" + (objectiveRepository.seq))
                .setOwnerId(ownerId).setDeptId(deptId).setVisibility(visibility)
                // is_public 一律给 0：本组测的是档位判定，不借公开墙那条老放行偷懒。
                // 唯一例外由 changeVisibility 那条用例显式验证「档位反推 is_public」。
                .setIsPublic("0").setWeight(new BigDecimal("10")).setLevel(1).setParentId(0L)
                .setStatus("active").setDelFlag("0");
        Long id = objectiveRepository.insert(o);
        loginDev();
        return id;
    }

    /** 当前登录人 = 研发部（管辖范围只有本部门） */
    private void loginDev() {
        service = build(currentCycles(), Scopes.forDeptTree(ME, DEPT_DEV, TREES));
    }

    /** 当前登录人 = 总经办（管辖范围含研发部，即 ME 的上级） */
    private void loginBoss() {
        service = build(currentCycles(), Scopes.forDeptTree(BOSS, DEPT_TOP, TREES));
    }

    /** 当前登录人 = 超管（ALL 档位） */
    private void loginSuperAdmin() {
        service = build(currentCycles(), Scopes.permissive());
    }

    private CycleStub currentCycles() {
        CycleStub cycles = new CycleStub();
        cycles.store(cycle(CYCLE));
        cycles.store(cycle(CYCLE_FOR_CREATE));
        return cycles;
    }

    private void assertReadable(Long id) {
        assertDoesNotThrow(() -> service.detail(id), "当前登录人应当读得到 id=" + id);
    }

    private void assertDenied(Long id) {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(id));
        assertTrue(ex.getMessage().contains("无权"), "拒绝必须报成权限问题，实际：" + ex.getMessage());
    }

    @Nested
    @Tag("dev")
    @DisplayName("档位解析")
    class Parsing {

        @Test
        @Tag("dev")
        @DisplayName("六个码值都能解析，且只有 private / specified 是收窄档")
        void codesAndNarrowing() {
            for (ObjectiveVisibilityEnum item : ObjectiveVisibilityEnum.values()) {
                assertEquals(item, ObjectiveVisibilityEnum.ofCode(item.getCode()),
                        "码值必须能回解自己：" + item.getCode());
            }
            assertEquals(List.of("private", "specified"),
                    java.util.Arrays.stream(ObjectiveVisibilityEnum.values())
                            .filter(ObjectiveVisibilityEnum::isNarrowing)
                            .map(ObjectiveVisibilityEnum::getCode).sorted().toList(),
                    "收窄档一旦变多，等于允许普通员工屏蔽掉经理的管辖可见性");
        }

        @Test
        @Tag("dev")
        @DisplayName("null 与未知码都返回 null（= 未声明），不兜底成默认档")
        void unknownCodeIsNotDefault() {
            assertNull(ObjectiveVisibilityEnum.ofCode(null));
            assertNull(ObjectiveVisibilityEnum.ofCode("future_tier"));
            assertEquals(ObjectiveVisibilityEnum.DEPT_SUB, ObjectiveVisibilityEnum.DEFAULT);
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("private：仅自己可见")
    class Private {

        @Test
        @Tag("dev")
        @DisplayName("🔴 同部门的别人看不到（收窄档必须盖掉部门放行，否则这档形同虚设）")
        void sameDeptOtherPersonDenied() {
            assertDenied(givenDeptDev("private"));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 上级经理也看不到（作者明确说只给自己，管辖关系不能绕过它）")
        void managerDenied() {
            Long id = givenDeptDev("private");
            loginBoss();

            assertDenied(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 协作人名单里的人也看不到（private 比 specified 更窄）")
        void collaboratorDenied() {
            Long id = givenDeptDev("private");
            collaborators.put(id, List.of(ME));

            assertDenied(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("负责人本人看得到——哪怕目标挂在别的部门")
        void ownerCanRead() {
            FeOkrObjective o = fixture("private", DEPT_FIN).setOwnerId(ME);
            Long id = objectiveRepository.insert(o);
            loginDev();

            assertReadable(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("创建人（非负责人）也看得到")
        void createByCanRead() {
            Long id = objectiveRepository.insert(fixture("private", DEPT_FIN).setCreateBy(ME));
            loginDev();

            assertReadable(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("超管看得到（后台与审计不受作者意愿限制）")
        void superAdminCanRead() {
            Long id = givenDeptDev("private");
            loginSuperAdmin();

            assertReadable(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("跨部门 + 上了公开墙也照样看不到（is_public 那条老放行不能绕过 private）")
        void publicWallCannotEscapePrivate() {
            Long id = objectiveRepository.insert(
                    fixture("private", DEPT_FIN).setIsPublic("1"));
            loginDev();

            assertDenied(id);
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("specified：指定成员可见")
    class Specified {

        @Test
        @Tag("dev")
        @DisplayName("名单内的人跨部门也能看（本档的受众就是名单，与部门无关）")
        void listedUserCanReadAcrossDept() {
            Long id = givenDeptFin("specified");
            collaborators.put(id, List.of(ME));

            assertReadable(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 名单外的同部门同事看不到（指定成员 = 只给这几个人）")
        void unlistedColleagueDenied() {
            assertDenied(givenDeptDev("specified"));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 名单里躺着别人的部门也不影响：经理没被指定就看不到")
        void managerNotListedDenied() {
            Long id = givenDeptDev("specified");
            collaborators.put(id, List.of(ME));
            loginBoss();

            assertDenied(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("负责人本人始终在受众里")
        void ownerAlwaysReadable() {
            Long id = objectiveRepository.insert(fixture("specified", DEPT_DEV).setOwnerId(ME));
            loginDev();

            assertReadable(id);
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("dept / dept_sub：部门两档（只叠加，不屏蔽管辖）")
    class DeptTiers {

        @Test
        @Tag("dev")
        @DisplayName("dept：本部门的目标可读")
        void ownDeptReadable() {
            assertReadable(givenDeptDev("dept"));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 dept：上级部门的目标对下级不可见（「仅本部门」不含上、不含外）")
        void deptTierExcludesParentDept() {
            assertDenied(given("dept", DEPT_TOP, OTHER));
        }

        @Test
        @Tag("dev")
        @DisplayName("dept：经理看下属部门的 dept 档目标照样可见（叠加档不屏蔽管辖）")
        void managerStillSeesSubordinateDept() {
            Long id = givenDeptDev("dept");
            loginBoss();

            assertReadable(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("dept_sub：上级部门的目标对下级可见（下级要看得见自己对齐到哪条目标）")
        void deptSubReadableForDescendant() {
            assertReadable(given("dept_sub", DEPT_TOP, OTHER));
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 dept_sub：另一棵树上的部门不可见（研发部看不到财务部的本部门目标）")
        void deptSubDeniesOtherBranch() {
            assertDenied(givenDeptFin("dept_sub"));
        }

        @Test
        @Tag("dev")
        @DisplayName("无部门归属的脏数据：部门两档都不放行，与既有取向一致")
        void nullDeptDenied() {
            assertDenied(given("dept_sub", null, OTHER));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("company / public_wall：全公司两档")
    class CompanyTiers {

        @Test
        @Tag("dev")
        @DisplayName("全公司可见：无关分支的人也可读（不需要上公开墙、不需要部门命中）")
        void companyReadableByAnyoneLoggedIn() {
            assertReadable(givenDeptFin("company"));
        }

        @Test
        @Tag("dev")
        @DisplayName("公开墙档同样对全公司可读")
        void publicWallReadableByAnyone() {
            assertReadable(givenDeptFin("public_wall"));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("未声明档位：沿用既有口径")
    class Undeclared {

        @Test
        @Tag("dev")
        @DisplayName("null：跨部门非公开依旧不可读（一条都不多放行）")
        void nullKeepsLegacyBehavior() {
            assertDenied(givenDeptFin(null));
        }

        @Test
        @Tag("dev")
        @DisplayName("null：本部门依旧可读、公开墙依旧全公司可读")
        void nullKeepsLegacyGrants() {
            assertReadable(givenDeptDev(null));
            Long id = objectiveRepository.insert(fixture(null, DEPT_FIN).setIsPublic("1"));
            loginDev();

            assertReadable(id);
        }

        @Test
        @Tag("dev")
        @DisplayName("未知码：既不放大也不收窄，按既有口径判（将来加档不至于把存量统一放宽）")
        void unknownCodeIsLegacy() {
            assertDenied(givenDeptFin("future_tier"));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("三条读路径口径一致")
    class ConsistentReadPaths {

        @Test
        @Tag("dev")
        @DisplayName("🔴 detail / listByCycle / page 对同一批目标的结论必须完全相同")
        void allPathsAgree() {
            Long privateOwnDept = givenDeptDev("private");
            Long companyOtherDept = objectiveRepository.insert(fixture("company", DEPT_FIN));
            Long deptSubParent = objectiveRepository.insert(fixture("dept_sub", DEPT_TOP));
            Long deptOtherBranch = objectiveRepository.insert(fixture("dept", DEPT_FIN));
            collaborators.put(deptOtherBranch, List.of(BOSS));
            loginDev();

            List<Long> expected = List.of(companyOtherDept, deptSubParent);
            List<Long> treeIds = service.listByCycle(CYCLE).stream().map(FeOkrObjective::getId).toList();
            PageResult<FeOkrObjective> page = service.page(1, 10, CYCLE, null, null, null, null);

            assertEquals(expected, treeIds, "对齐树的口径：" + treeIds);
            assertEquals(expected, page.getRows().stream().map(FeOkrObjective::getId).toList(),
                    "分页的口径必须与对齐树一致");
            assertEquals(page.getRows().size(), page.getTotal(),
                    "内存分页的 total 与行数不符，分页条就会自相矛盾");
            // 同一批目标逐条走详情：放行/拦截的结论要和列表完全对齐
            expected.forEach(ObjectiveVisibilityTest.this::assertReadable);
            assertDenied(privateOwnDept);
            assertDenied(deptOtherBranch);
        }

        @Test
        @Tag("dev")
        @DisplayName("指定成员跨部门的目标，列表里也应当出现（否则等于只能靠猜 id 才看得到）")
        void specifiedAcrossDeptAppearsInListing() {
            Long id = givenDeptFin("specified");
            collaborators.put(id, List.of(ME));

            assertTrue(service.listByCycle(CYCLE).stream().anyMatch(o -> o.getId().equals(id)),
                    "详情能点进去、列表却找不到，用户只会以为数据丢了");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("设置与修改档位")
    class WriteVisibility {

        @Test
        @Tag("dev")
        @DisplayName("新建不传档位 → 默认档 dept_sub，is_public 落 0")
        void createDefaultsToDeptSub() {
            Long id = service.create(new FeOkrObjective().setCycleId(CYCLE_FOR_CREATE)
                    .setTitle("新目标").setOwnerId(ME).setDeptId(DEPT_DEV)
                    .setWeight(new BigDecimal("100")));

            FeOkrObjective saved = objectiveRepository.selectById(id);
            assertEquals(ObjectiveVisibilityEnum.DEFAULT.getCode(), saved.getVisibility());
            assertEquals("0", saved.getIsPublic());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 旧客户端只传 is_public=1（没有档位字段）→ 翻成 public_wall，不把目标从墙上摘下来")
        void legacyPublicFlagIsPreserved() {
            Long id = service.create(new FeOkrObjective().setCycleId(CYCLE_FOR_CREATE)
                    .setTitle("公开墙老数据").setOwnerId(ME).setDeptId(DEPT_DEV)
                    .setIsPublic("1").setWeight(new BigDecimal("0")));

            FeOkrObjective saved = objectiveRepository.selectById(id);
            assertEquals("public_wall", saved.getVisibility());
            assertEquals("1", saved.getIsPublic(), "老客户端的公开开关必须继续生效");
        }

        @Test
        @Tag("dev")
        @DisplayName("新建传 specified + 名单 → 档位与名单一起落库")
        void createWithSpecifiedMembers() {
            Long id = service.create(new FeOkrObjective().setCycleId(CYCLE_FOR_CREATE)
                    .setTitle("只给两个人看").setOwnerId(ME).setDeptId(DEPT_DEV)
                    .setWeight(new BigDecimal("0")).setVisibility("specified")
                    .setCollaboratorIds(List.of(BOSS, OTHER)));

            assertEquals("specified", objectiveRepository.selectById(id).getVisibility());
            assertEquals(List.of(BOSS, OTHER), collaborators.lastReplaced.get(id),
                    "指定成员的名单就是协作人名单，必须同一事务落库");
        }

        @Test
        @Tag("dev")
        @DisplayName("未知码直接拒绝（写侧必须严：拼错的码落库会变成「未声明」而悄悄放宽）")
        void createRejectsUnknownCode() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(
                    new FeOkrObjective().setCycleId(CYCLE_FOR_CREATE).setTitle("O").setOwnerId(ME)
                            .setWeight(new BigDecimal("0")).setVisibility("everybody")));
            assertTrue(ex.getMessage().contains("可见性"), "实际：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("作者改档位 → 生效、is_public 按档位反推、只留 visibility 一行痕")
        void authorChangesVisibility() {
            Long id = objectiveRepository.insert(fixture("dept", DEPT_DEV).setOwnerId(ME));
            loginDev();
            trace.clear();

            service.changeVisibility(id, "public_wall");

            FeOkrObjective saved = objectiveRepository.selectById(id);
            assertEquals("public_wall", saved.getVisibility());
            assertEquals("1", saved.getIsPublic(), "档位是唯一真源，is_public 必须由它反推");
            assertEquals(List.of("isPublic", "visibility"), trace.fields("objective", id),
                    "改档位要能被审计出来，且不相关的字段不能跟着变（顺序=实体声明序）："
                            + trace.fields("objective", id));
        }

        @Test
        @Tag("dev")
        @DisplayName("从公开墙改回窄档 → is_public 一起回到 0（两列不留矛盾状态）")
        void downgradeFromPublicWall() {
            Long id = objectiveRepository.insert(
                    fixture("public_wall", DEPT_DEV).setOwnerId(ME).setIsPublic("1"));
            loginDev();

            service.changeVisibility(id, "private");

            assertEquals("0", objectiveRepository.selectById(id).getIsPublic());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 非作者改档位 → 拒绝（档位表达作者意愿，同事不能替他决定给谁看）")
        void otherUserCannotChange() {
            Long id = givenDeptDev("dept");

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.changeVisibility(id, "company"));
            assertTrue(ex.getMessage().contains("可见性"), "实际：" + ex.getMessage());
            assertEquals("dept", objectiveRepository.selectById(id).getVisibility(), "被拒的写不能改数据");
        }

        @Test
        @Tag("dev")
        @DisplayName("超管可以替任何人改档位（管理员处理误设的 private）")
        void superAdminCanChange() {
            Long id = givenDeptDev("private");
            loginSuperAdmin();

            service.changeVisibility(id, "company");

            assertEquals("company", objectiveRepository.selectById(id).getVisibility());
        }

        @Test
        @Tag("dev")
        @DisplayName("未知码 → 拒绝且不动原档位")
        void changeRejectsUnknownCode() {
            Long id = objectiveRepository.insert(fixture("dept", DEPT_DEV).setOwnerId(ME));
            loginDev();

            assertThrows(ServiceException.class, () -> service.changeVisibility(id, "all"));
            assertEquals("dept", objectiveRepository.selectById(id).getVisibility());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 整表更新不带档位字段 → 档位与 is_public 原样保留（旧客户端不该被顺手改窄）")
        void updateWithoutVisibilityKeepsTier() {
            Long id = objectiveRepository.insert(
                    fixture("public_wall", DEPT_DEV).setOwnerId(ME).setIsPublic("1"));
            loginDev();

            FeOkrObjective form = formOf(id);
            form.setTitle("改个标题");
            service.update(form);

            FeOkrObjective saved = objectiveRepository.selectById(id);
            assertEquals("public_wall", saved.getVisibility());
            assertEquals("1", saved.getIsPublic());
            assertEquals("改个标题", saved.getTitle());
        }

        @Test
        @Tag("dev")
        @DisplayName("整表更新带新档位 → 只有作者能改，别人改就整条拒绝")
        void updateWithVisibilityIsAuthorOnly() {
            Long mine = objectiveRepository.insert(fixture("dept", DEPT_DEV).setOwnerId(ME));
            FeOkrObjective mineForm = formOf(mine);
            mineForm.setVisibility("company");
            service.update(mineForm);
            assertEquals("company", objectiveRepository.selectById(mine).getVisibility());

            Long others = givenDeptDev("dept");
            FeOkrObjective otherForm = formOf(others);
            otherForm.setVisibility("company");
            assertThrows(ServiceException.class, () -> service.update(otherForm));
        }

        /**
         * 复制一份「表单」实体（不传档位字段，模拟只改标题的编辑动作）。
         * 不能直接改仓储里取出的实例——本替身返回同一个对象，改了等于把「改动前」一起改了。
         */
        private FeOkrObjective formOf(Long id) {
            FeOkrObjective exist = objectiveRepository.selectById(id);
            FeOkrObjective form = new FeOkrObjective();
            form.setId(exist.getId());
            form.setTitle(exist.getTitle());
            form.setOwnerId(exist.getOwnerId());
            form.setDeptId(exist.getDeptId());
            form.setWeight(exist.getWeight());
            form.setIsPublic(exist.getIsPublic());
            return form;
        }
    }

    /** 夹具本体：负责人固定是「别人」，档位与部门由调用方给定，is_public 一律 0 */
    private FeOkrObjective fixture(String visibility, Long deptId) {
        return new FeOkrObjective().setCycleId(CYCLE).setTitle("O-" + visibility + "-" + deptId)
                .setOwnerId(OTHER).setDeptId(deptId).setVisibility(visibility).setIsPublic("0")
                .setWeight(new BigDecimal("10")).setLevel(1).setParentId(0L)
                .setStatus("active").setDelFlag("0");
    }

    // ---------------- 内存替身 ----------------

    private static class ObjectiveStub implements FeOkrObjectiveRepository {
        private final List<FeOkrObjective> store = new ArrayList<>();
        private long seq = 1;

        @Override public FeOkrObjective selectById(Long id) {
            return store.stream().filter(o -> o.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return store.stream().filter(o -> ids.contains(o.getId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId()) && ownerId.equals(o.getOwnerId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId()) && deptIds.contains(o.getDeptId())).toList();
        }
        @Override public List<FeOkrObjective> selectByParentId(Long parentId) {
            return store.stream().filter(o -> parentId.equals(o.getParentId())).toList();
        }
        @Override public PageResult<FeOkrObjective> selectPage(int p, int s, Long c, Long ow, Long d,
                                                               String st, String kw, Long scopeUserId,
                                                               Collection<Long> collaboratorObjectiveIds) {
            // 复刻真实仓储的过滤语义（含 SELF 的 owner/协作人 OR 组、private 收窄），
            // 否则「个人视图」那类用例会因为桩什么都不筛而假绿。
            List<FeOkrObjective> rows = store.stream()
                    .filter(o -> c == null || c.equals(o.getCycleId()))
                    .filter(o -> ow == null || ow.equals(o.getOwnerId()))
                    .filter(o -> scopeUserId == null
                            || scopeUserId.equals(o.getOwnerId())
                            || scopeUserId.equals(o.getCreateBy())
                            || (collaboratorObjectiveIds != null && collaboratorObjectiveIds.contains(o.getId())))
                    .filter(o -> scopeUserId == null
                            || !"private".equals(o.getVisibility())
                            || scopeUserId.equals(o.getOwnerId())
                            || scopeUserId.equals(o.getCreateBy()))
                    .filter(o -> d == null || d.equals(o.getDeptId()))
                    .filter(o -> st == null || st.equals(o.getStatus()))
                    .filter(o -> kw == null || (o.getTitle() != null && o.getTitle().contains(kw)))
                    .toList();
            int size = s <= 0 ? 10 : s;
            int from = Math.min(rows.size(), Math.max(0, (Math.max(1, p) - 1) * size));
            int to = Math.min(rows.size(), from + size);
            return PageResult.of(rows.subList(from, to), rows.size(), p, size);
        }
        @Override public Long insert(FeOkrObjective o) {
            if (o.getId() == null) {
                o.setId(seq++);
            } else {
                seq = Math.max(seq, o.getId() + 1);
            }
            store.add(o);
            return o.getId();
        }
        @Override public int update(FeOkrObjective o) {
            FeOkrObjective e = selectById(o.getId());
            if (e == null) {
                return 0;
            }
            store.set(store.indexOf(e), o);
            return 1;
        }
        @Override public int deleteById(Long id) {
            FeOkrObjective e = selectById(id);
            if (e == null) {
                return 0;
            }
            e.setDelFlag("1");
            return 1;
        }
        @Override public long countByCycleAndOwner(Long cycleId, Long ownerId) {
            return selectByCycleAndOwner(cycleId, ownerId).size();
        }
        @Override public List<Long> selectDistinctDeptIds() {
            return store.stream().map(FeOkrObjective::getDeptId).distinct().toList();
        }
    }

    /**
     * 协作人替身：{@code specified} 档的名单就在这里，同时承接 create/update 的覆盖写入。
     * 刻意不用 {@code OkrTestRelationRepos.emptyCollaborators()}——空实现会让
     * 指定成员档永远走「不放行」分支，那条用例就变成恒真。
     */
    private static class CollaboratorStub implements FeOkrObjectiveCollaboratorRepository {
        private final Map<Long, List<Long>> byObjective = new LinkedHashMap<>();
        /** 记录最近一次 replace，用于断言名单真的按提交内容落库 */
        final Map<Long, List<Long>> lastReplaced = new LinkedHashMap<>();

        void put(Long objectiveId, List<Long> userIds) {
            byObjective.put(objectiveId, List.copyOf(userIds));
        }

        @Override public List<Long> selectUserIdsByObjectiveId(Long objectiveId) {
            return byObjective.getOrDefault(objectiveId, List.of());
        }
        @Override public Map<Long, List<Long>> selectUserIdsByObjectiveIds(Collection<Long> objectiveIds) {
            Map<Long, List<Long>> result = new LinkedHashMap<>();
            objectiveIds.forEach(id -> {
                List<Long> users = byObjective.get(id);
                if (users != null) {
                    result.put(id, users);
                }
            });
            return result;
        }
        @Override public List<Long> selectObjectiveIdsByUserId(Long userId) {
            return byObjective.entrySet().stream().filter(e -> e.getValue().contains(userId))
                    .map(Map.Entry::getKey).toList();
        }
        @Override public boolean exists(Long objectiveId, Long userId) {
            return byObjective.getOrDefault(objectiveId, List.of()).contains(userId);
        }
        @Override public void replace(Long objectiveId, List<Long> userIds) {
            put(objectiveId, userIds);
            lastReplaced.put(objectiveId, List.copyOf(userIds));
        }
    }

    private static class KeyResultStub implements FeOkrKeyResultRepository {
        @Override public FeOkrKeyResult selectById(Long id) {
            return null;
        }
        @Override public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            return List.of();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return List.of();
        }
        @Override public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> ids) {
            return List.of();
        }
        @Override public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return List.of();
        }
        @Override public PageResult<FeOkrKeyResult> selectPage(int p, int s, Long c, Long o, Long ow,
                                                               String st, String kw) {
            return PageResult.empty(p, s);
        }
        @Override public Long insert(FeOkrKeyResult k) {
            return k.getId();
        }
        @Override public int update(FeOkrKeyResult k) {
            return 1;
        }
        @Override public int deleteById(Long id) {
            return 1;
        }
        @Override public long countByObjectiveId(Long objectiveId) {
            return 0;
        }
    }

    private static class CycleStub implements FeOkrCycleRepository {
        private final List<FeOkrCycle> store = new ArrayList<>();

        void store(FeOkrCycle c) {
            store.add(c);
        }

        @Override public FeOkrCycle selectById(Long id) {
            return store.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
        }
        @Override public FeOkrCycle selectCurrent() {
            return null;
        }
        @Override public PageResult<FeOkrCycle> selectPage(int p, int s, String st, String kw) {
            return PageResult.empty(p, s);
        }
        @Override public List<FeOkrCycle> selectAll() {
            return List.copyOf(store);
        }
        @Override public Long insert(FeOkrCycle c) {
            store.add(c);
            return c.getId();
        }
        @Override public int update(FeOkrCycle c) {
            return 1;
        }
        @Override public int deleteById(Long id) {
            return 1;
        }
        @Override public int clearCurrentExcept(Long keepId) {
            return 0;
        }
    }
}
