package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPosImportCmd;
import org.flowengine.partner.application.cmd.PartnerPosImportParseCmd;
import org.flowengine.partner.application.dto.PartnerPosImportResultVO;
import org.flowengine.partner.application.service.impl.FePartnerPosImportServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;
import org.flowengine.partner.domain.repository.FePartnerPosImportRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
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
 * POS 导入记录应用服务契约口径测试（契约 04 卷 §4.4 posImport，owner 档）。
 * 钉住新建缺省（pending/统计 0）、importCsv 格式闸（非 CSV 不改状态）、表头校验、
 * 每行首错 + 物理行号、空行跳过、统计回写与 parseNote 条件文案、越权 403。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPosImportServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "POS 导入记录不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该POS 导入记录";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerPosImportServiceImpl service = new FePartnerPosImportServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("POS 导入记录信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerPosImportCmd())).getMessage());
            PartnerPosImportCmd cmd = cmd(101L, "2026-11", "pos-2026-11.csv");
            cmd.setPeriod(null);
            assertEquals("期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026-11");
            cmd.setFileName(null);
            assertEquals("文件名为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setFileName("pos-2026-11.csv");
            Long id = service.create(cmd);
            FePartnerPosImport e = repo.selectById(id);
            assertEquals("pending", e.getStatus(), "新建 pending");
            assertEquals(0, e.getTotalRows());
            assertEquals(0, e.getSuccessRows());
            assertEquals(0, e.getErrorRows());
            assertEquals("", e.getImportTime());
            assertEquals("", e.getParseNote());
            assertEquals(ME, e.getOwnerId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 解析_格式闸与表头校验() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.importCsv(999999L, parseCmd("sku,date,qty,amount"))).getMessage());

            Long xlsxId = service.create(cmd(101L, "2026-11", "pos.xlsx"));
            assertEquals("文件格式不支持（仅支持 CSV），需转 CSV 后重新导入",
                    assertThrows(ServiceException.class, () -> service.importCsv(xlsxId, parseCmd("sku,date,qty,amount"))).getMessage());
            assertEquals("pending", repo.selectById(xlsxId).getStatus(), "格式不支持不改状态");

            Long id = service.create(cmd(101L, "2026-11", "pos.csv"));
            assertEquals("POS 文件内容不能为空",
                    assertThrows(ServiceException.class, () -> service.importCsv(id, null)).getMessage());
            assertEquals("POS 文件内容不能为空",
                    assertThrows(ServiceException.class, () -> service.importCsv(id, parseCmd("  "))).getMessage());
            assertEquals("POS 文件表头不正确，应为 sku,date,qty,amount",
                    assertThrows(ServiceException.class, () -> service.importCsv(id, parseCmd("sku,qty,amount\ncell,1,2"))).getMessage());
            assertEquals("pending", repo.selectById(id).getStatus(), "表头错误不改状态");
        }
    }

    @Test
    void 解析_成功行与统计回写() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd(101L, "2026-11", "pos.csv"));
            String content = "SKU,DATE,QTY,AMOUNT\n"
                    + "SKU-A,2026-11-01,10,100\n"
                    + "\n"
                    + "SKU-B,2026-11-02,5,50.5\n";
            PartnerPosImportResultVO vo = service.importCsv(id, parseCmd(content));
            assertEquals(2, vo.getTotal(), "空行跳过不计");
            assertEquals(2, vo.getSuccess());
            assertTrue(vo.getErrors().isEmpty());

            FePartnerPosImport e = repo.selectById(id);
            assertEquals("parsed", e.getStatus());
            assertEquals(2, e.getTotalRows());
            assertEquals(2, e.getSuccessRows());
            assertEquals(0, e.getErrorRows());
            assertEquals(LocalDate.now().toString(), e.getImportTime());
            assertEquals("按标准模板完成列映射与校验", e.getParseNote());
        }
    }

    @Test
    void 解析_每行首错与物理行号() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd(101L, "2026-11", "pos.csv"));
            String content = "sku,date,qty,amount\n"
                    + "SKU-A,2026-11-01,10,100\n"
                    + "SKU-B,2026-11-02,abc,50\n"
                    + ",2026-11-03,5,50\n"
                    + "SKU-C,2026-11-04,5\n"
                    + "SKU-D,2026/11/05,5,50\n"
                    + "SKU-E,2026-11-06,-1,50\n"
                    + "SKU-F,2026-11-07,5,-2\n";
            PartnerPosImportResultVO vo = service.importCsv(id, parseCmd(content));
            assertEquals(7, vo.getTotal());
            assertEquals(1, vo.getSuccess());
            assertEquals(6, vo.getErrors().size());
            assertEquals(3, vo.getErrors().get(0).getRow(), "物理行号含表头");
            assertEquals("数量必须为非负整数", vo.getErrors().get(0).getReason());
            assertEquals(4, vo.getErrors().get(1).getRow());
            assertEquals("SKU 不能为空", vo.getErrors().get(1).getReason());
            assertEquals(5, vo.getErrors().get(2).getRow());
            assertEquals("列数不正确，应为 4 列（sku,date,qty,amount）", vo.getErrors().get(2).getReason());
            assertEquals(6, vo.getErrors().get(3).getRow());
            assertEquals("日期格式不正确，应为 yyyy-MM-dd", vo.getErrors().get(3).getReason());
            assertEquals(7, vo.getErrors().get(4).getRow());
            assertEquals("数量必须为非负整数", vo.getErrors().get(4).getReason());
            assertEquals(8, vo.getErrors().get(5).getRow());
            assertEquals("金额必须为非负数", vo.getErrors().get(5).getReason());

            FePartnerPosImport e = repo.selectById(id);
            assertEquals("parsed", e.getStatus());
            assertEquals(7, e.getTotalRows());
            assertEquals(1, e.getSuccessRows());
            assertEquals(6, e.getErrorRows());
            assertEquals("解析完成，6 行未通过校验", e.getParseNote());
        }
    }

    @Test
    void 修改删除与越权_守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd(101L, "2026-11", "pos.csv"));
            PartnerPosImportCmd partial = new PartnerPosImportCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setRemark("补注");
            service.update(partial);
            assertEquals("补注", repo.selectById(id).getRemark());
            assertEquals(2, repo.selectById(id).getVersion());

            PartnerPosImportCmd wrongVersion = new PartnerPosImportCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            assertEquals("POS 导入记录 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的 POS 导入记录",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long otherId = seedOther();
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.importCsv(otherId, parseCmd("sku,date,qty,amount\nSKU-A,2026-11-01,1,1")));
            assertEquals(FORBIDDEN, ex.getMessage());
            assertEquals(Integer.valueOf(403), ex.getCode());
            assertEquals("pending", repo.selectById(otherId).getStatus(), "越权解析不得落库");

            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd(101L, "2026-11", "pos.csv"));
            seedOther();
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerPosImportQuery allQuery = new FePartnerPosImportQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerPosImport> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerPosImportQuery allQuery = new FePartnerPosImportQuery();
            allQuery.setScope("all");
            assertEquals(2, service.page(1, 10, allQuery).getTotal(), "超管 all 不收敛");
        }
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(LoginHelper::getDeptId).thenReturn(100L);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private static PartnerPosImportCmd cmd(Long partnerId, String period, String fileName) {
        PartnerPosImportCmd cmd = new PartnerPosImportCmd();
        cmd.setPartnerId(partnerId);
        cmd.setPeriod(period);
        cmd.setFileName(fileName);
        return cmd;
    }

    private static PartnerPosImportParseCmd parseCmd(String content) {
        PartnerPosImportParseCmd cmd = new PartnerPosImportParseCmd();
        cmd.setContent(content);
        return cmd;
    }

    private Long seedOther() {
        FePartnerPosImport e = new FePartnerPosImport();
        e.setPartnerId(102L);
        e.setPeriod("2026-11");
        e.setFileName("other.csv");
        e.setTotalRows(0);
        e.setSuccessRows(0);
        e.setErrorRows(0);
        e.setStatus("pending");
        e.setImportTime("");
        e.setParseNote("");
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static final class FakeRepository implements FePartnerPosImportRepository {
        private final Map<Long, FePartnerPosImport> rows = new LinkedHashMap<>();
        private long idSeq = 2120L;
        boolean failNextUpdate;

        private List<FePartnerPosImport> alive() {
            List<FePartnerPosImport> result = new ArrayList<>();
            for (FePartnerPosImport o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerPosImport> selectPage(int pageNum, int pageSize, FePartnerPosImportQuery query) {
            List<FePartnerPosImport> visible = new ArrayList<>();
            for (FePartnerPosImport o : alive()) {
                if (query.getOwnerId() != null && !Objects.equals(o.getOwnerId(), query.getOwnerId())) {
                    continue;
                }
                if (query.getDeptId() != null && !Objects.equals(o.getDeptId(), query.getDeptId())) {
                    continue;
                }
                visible.add(o);
            }
            return slice(visible, pageNum, pageSize);
        }

        @Override
        public FePartnerPosImport selectById(Long id) {
            FePartnerPosImport o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerPosImport entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPosImport entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPosImport stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPosImport next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPosImport o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPosImport copy(FePartnerPosImport s) {
            FePartnerPosImport d = new FePartnerPosImport();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setPeriod(s.getPeriod());
            d.setFileName(s.getFileName());
            d.setTotalRows(s.getTotalRows());
            d.setSuccessRows(s.getSuccessRows());
            d.setErrorRows(s.getErrorRows());
            d.setStatus(s.getStatus());
            d.setImportTime(s.getImportTime());
            d.setParseNote(s.getParseNote());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }
}