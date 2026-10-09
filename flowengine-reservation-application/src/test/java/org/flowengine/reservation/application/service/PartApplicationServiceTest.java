package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPart;
import org.flowengine.reservation.domain.repository.FeRsvPartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配件耗材测试。
 * 20261007-chenweihua：库存扣减只认条件更新的影响行数，
 * 与时段库存同源——先查后写会让两个维修单领出两倍配件。
 */
@Tag("dev")
@DisplayName("配件耗材与库存扣减")
class PartApplicationServiceTest {

    private PartApplicationService service;
    private List<FeRsvPart> parts;

    @BeforeEach
    void setUp() {
        parts = new ArrayList<>();
        service = new PartApplicationService(new StubRepository());
    }

    @Test
    @DisplayName("库存充足时扣减成功")
    void deductWithEnoughStock() {
        parts.add(part(1L, "FILTER", 100));
        service.deductStock(1L, 30);
        assertEquals(70, parts.get(0).getStock());
    }

    @Test
    @DisplayName("库存刚好够时可扣减为 0")
    void deductToExactZero() {
        parts.add(part(1L, "FILTER", 30));
        service.deductStock(1L, 30);
        assertEquals(0, parts.get(0).getStock());
    }

    @Test
    @DisplayName("库存不足时抛异常且库存不变")
    void deductInsufficientStock() {
        parts.add(part(1L, "FILTER", 10));
        assertThrows(ServiceException.class, () -> service.deductStock(1L, 30));
        // 关键：不能扣成负数，也不能部分扣减
        assertEquals(10, parts.get(0).getStock());
    }

    @Test
    @DisplayName("stock=-1（不管理库存）直接放过")
    void unmanagedStockSkipsDeduct() {
        // source=stock 之外的配件本就没有仓库账，
        // 扣减它们只会因为 stock=-1 而永远失败
        parts.add(part(1L, "CUSTOMER_PART", -1));
        service.deductStock(1L, 5);
        assertEquals(-1, parts.get(0).getStock());
    }

    @Test
    @DisplayName("配件不存在抛异常")
    void deductUnknownPart() {
        assertThrows(ServiceException.class, () -> service.deductStock(999L, 1));
    }

    @Test
    @DisplayName("领用数量为 0 或负数被拒")
    void deductNonPositiveCount() {
        parts.add(part(1L, "FILTER", 100));
        assertThrows(ServiceException.class, () -> service.deductStock(1L, 0));
        assertThrows(ServiceException.class, () -> service.deductStock(1L, -5));
    }

    @Test
    @DisplayName("领用数量超上限被拒")
    void deductExceedsLimit() {
        parts.add(part(1L, "FILTER", 100000));
        assertThrows(ServiceException.class, () -> service.deductStock(1L, 10000));
    }

    @Test
    @DisplayName("主键为空被拒")
    void deductNullId() {
        assertThrows(ServiceException.class, () -> service.deductStock(null, 1));
    }

    // ===== 保存校验 =====

    @Test
    @DisplayName("编码重复被拒")
    void saveRejectsDuplicateCode() {
        parts.add(part(1L, "FILTER", 100));
        FeRsvPart dup = part(null, "FILTER", 10);
        dup.setName("重复编码");
        assertThrows(ServiceException.class, () -> service.save(dup));
    }

    @Test
    @DisplayName("编码为空被拒")
    void saveRejectsBlankCode() {
        FeRsvPart p = part(null, "  ", 10);
        p.setName("X");
        assertThrows(ServiceException.class, () -> service.save(p));
    }

    @Test
    @DisplayName("名称为空被拒")
    void saveRejectsBlankName() {
        FeRsvPart p = part(null, "X", 10);
        p.setName(" ");
        assertThrows(ServiceException.class, () -> service.save(p));
    }

    @Test
    @DisplayName("库存为 null 时补哨兵 -1")
    void saveDefaultsStockToUnmanaged() {
        // 不补的话落库会撞 NOT NULL，且语义上「未填」最可能就是不管理库存
        FeRsvPart p = part(null, "NEW_PART", null);
        p.setName("新配件");
        service.save(p);
        assertEquals(-1, parts.get(0).getStock());
    }

    @Test
    @DisplayName("非法负库存被拒")
    void saveRejectsAbnormalStock() {
        // -5 既不是「不管理」也没库存，是配错的中间态，放过去会让扣减逻辑说不清
        FeRsvPart p = part(null, "X", -5);
        p.setName("X");
        assertThrows(ServiceException.class, () -> service.save(p));
    }

    @Test
    @DisplayName("价格为 null 时补 0")
    void saveDefaultsPriceToZero() {
        FeRsvPart p = part(null, "X", 10);
        p.setName("X");
        p.setPrice(null);
        service.save(p);
        assertEquals(BigDecimal.ZERO, parts.get(0).getPrice());
    }

    // ===== 查询 =====

    @Test
    @DisplayName("批量查空列表返回空集合而非 null")
    void listByIdsEmptySafe() {
        assertNotNull(service.listByIds(null));
        assertTrue(service.listByIds(List.of()).isEmpty());
    }

    @Test
    @DisplayName("编码为空白返回 null")
    void detailByBlankCode() {
        assertEquals(null, service.detailByCode("  "));
        assertEquals(null, service.detailByCode(null));
    }

    @Test
    @DisplayName("stockManaged 判定：-1 为不管理，其余为管理")
    void stockManagedSemantics() {
        parts.add(part(1L, "A", -1));
        parts.add(part(2L, "B", 0));
        assertFalse(parts.get(0).stockManaged());
        assertTrue(parts.get(1).stockManaged());
    }

    private FeRsvPart part(Long id, String code, Integer stock) {
        FeRsvPart p = new FeRsvPart();
        p.setId(id);
        p.setCode(code);
        p.setName("配件-" + code);
        p.setStock(stock);
        p.setPrice(new BigDecimal("10.00"));
        p.setStatus("0");
        p.setDelFlag("0");
        return p;
    }

    /** 仓储替身：条件扣减带 stock >= count 下界，模拟真实 SQL 语义 */
    private class StubRepository implements FeRsvPartRepository {

        @Override
        public FeRsvPart selectById(Long id) {
            return parts.stream().filter(p -> p.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public FeRsvPart selectByCode(String code) {
            return parts.stream().filter(p -> code.equals(p.getCode())).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvPart> selectByIds(List<Long> ids) {
            return parts.stream().filter(p -> ids.contains(p.getId())).toList();
        }

        @Override
        public PageResult<FeRsvPart> selectPage(int pageNum, int pageSize, String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public int decreaseStock(Long id, int count) {
            FeRsvPart p = selectById(id);
            // 关键：带下界谓词，库存不足时影响 0 行而非扣成负数
            if (p == null || p.getStock() == null || p.getStock() < count) {
                return 0;
            }
            p.setStock(p.getStock() - count);
            return 1;
        }

        @Override
        public Long insert(FeRsvPart part) {
            if (part.getId() == null) {
                part.setId((long) (parts.size() + 100));
            }
            parts.add(part);
            return part.getId();
        }

        @Override
        public int update(FeRsvPart part) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return parts.removeIf(p -> p.getId().equals(id)) ? 1 : 0;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return parts.stream().anyMatch(p -> code.equals(p.getCode())
                    && (excludeId == null || !excludeId.equals(p.getId())));
        }
    }
}
