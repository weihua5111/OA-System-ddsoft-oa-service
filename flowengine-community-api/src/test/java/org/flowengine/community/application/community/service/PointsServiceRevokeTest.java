package org.flowengine.community.application.community.service;

import org.flowengine.community.domain.model.community.aggregate.PointsAccount;
import org.flowengine.community.domain.model.community.aggregate.PointsRecord;
import org.flowengine.community.domain.repository.community.PointsRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 积分发放/扣减转移侧单测（问答悬赏重构 T5）。
 *
 * <p>关键口径：revokeSettle 允许把余额扣成负数（转移策略，设计书 §4.4 已确认），
 * 流水 delta 为负且 bizType=QA_REVOKE；grantReward 流水 delta 为正；
 * amount&lt;=0 两方法均直接返回 true 且不触库。
 *
 * <p>2026-12-03 架构债务解耦收尾：PointsService 已从 2 个 Mapper 改为只依赖 domain 端口
 * {@link PointsRepository}。本测试由旧 Mapper/PO Mock 迁移为语义化 Repository Mock，
 * 断言口径（账户变更 + 流水字段）逐项保持不变。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class PointsServiceRevokeTest {

    @Mock
    private PointsRepository pointsRepository;
    @InjectMocks
    private PointsService service;

    @Test
    @DisplayName("revokeSettle 扣可用并写 QA_REVOKE 负 delta 流水")
    void revokeWritesNegativeDeltaWithQaRevokeBizType() {
        when(pointsRepository.countAccountByUserId(1L)).thenReturn(1L);
        when(pointsRepository.debitAvailable(1L, 50)).thenReturn(1);
        when(pointsRepository.findAccountByUserId(1L)).thenReturn(account(30));

        boolean ok = service.revokeSettle(1L, "张三", 100L, 50, "采纳更换扣回旧答主悬赏");

        assertTrue(ok);
        verify(pointsRepository).debitAvailable(1L, 50);
        ArgumentCaptor<PointsRecord> captor = ArgumentCaptor.forClass(PointsRecord.class);
        verify(pointsRepository).insertRecord(captor.capture());
        PointsRecord rec = captor.getValue();
        assertEquals(1L, rec.getUserId());
        assertEquals("QA_REVOKE", rec.getBizType());
        assertEquals(100L, rec.getRefId());
        assertEquals(-50, rec.getDelta());
        assertEquals(30, rec.getAfterPoints());
        assertEquals(80, rec.getBeforePoints());
        assertEquals("采纳更换扣回旧答主悬赏", rec.getRemark());
        assertEquals("张三", rec.getCreateBy());
    }

    @Test
    @DisplayName("revokeSettle 允许扣成负余额，流水 afterPoints 如实记负值")
    void revokeAllowsNegativeBalance() {
        when(pointsRepository.countAccountByUserId(1L)).thenReturn(1L);
        when(pointsRepository.debitAvailable(1L, 50)).thenReturn(1);
        when(pointsRepository.findAccountByUserId(1L)).thenReturn(account(-20));

        boolean ok = service.revokeSettle(1L, "张三", 100L, 50, "采纳更换扣回");

        assertTrue(ok);
        ArgumentCaptor<PointsRecord> captor = ArgumentCaptor.forClass(PointsRecord.class);
        verify(pointsRepository).insertRecord(captor.capture());
        PointsRecord rec = captor.getValue();
        assertEquals(-50, rec.getDelta());
        assertEquals(-20, rec.getAfterPoints());
        assertEquals(30, rec.getBeforePoints());
    }

    @Test
    @DisplayName("grantReward 加可用并写正 delta 流水，bizType 透传")
    void grantWritesPositiveDelta() {
        when(pointsRepository.countAccountByUserId(2L)).thenReturn(1L);
        when(pointsRepository.creditToTotal(2L, 30)).thenReturn(1);
        when(pointsRepository.findAccountByUserId(2L)).thenReturn(account(130));

        boolean ok = service.grantReward(2L, "李四", "QA_ACCEPTED", 200L, 30, "回答被采纳奖励");

        assertTrue(ok);
        verify(pointsRepository).creditToTotal(2L, 30);
        ArgumentCaptor<PointsRecord> captor = ArgumentCaptor.forClass(PointsRecord.class);
        verify(pointsRepository).insertRecord(captor.capture());
        PointsRecord rec = captor.getValue();
        assertEquals(2L, rec.getUserId());
        assertEquals("QA_ACCEPTED", rec.getBizType());
        assertEquals(200L, rec.getRefId());
        assertEquals(30, rec.getDelta());
        assertEquals(130, rec.getAfterPoints());
        assertEquals(100, rec.getBeforePoints());
        assertEquals("李四", rec.getCreateBy());
    }

    @Test
    @DisplayName("refundReward 解冻回可用（settleFrozen），流水 delta=0 且 bizType=REWARD_REFUND")
    void refundUnfreezesBackToAvailable() {
        when(pointsRepository.settleFrozen(1L, 20)).thenReturn(1);
        when(pointsRepository.findAccountByUserId(1L)).thenReturn(account(100));

        boolean ok = service.refundReward(1L, 300L, 20, "张三");

        assertTrue(ok);
        verify(pointsRepository).settleFrozen(1L, 20);
        verify(pointsRepository, never()).debitFromFrozen(anyLong(), anyInt());
        ArgumentCaptor<PointsRecord> captor = ArgumentCaptor.forClass(PointsRecord.class);
        verify(pointsRepository).insertRecord(captor.capture());
        PointsRecord rec = captor.getValue();
        assertEquals("REWARD_REFUND", rec.getBizType());
        assertEquals(300L, rec.getRefId());
        assertEquals(0, rec.getDelta());
        assertEquals(100, rec.getAfterPoints());
    }

    @Test
    @DisplayName("refundReward frozen 不足（settleFrozen 影响 0 行）返回 false 且不写流水")
    void refundReturnsFalseWhenFrozenInsufficient() {
        when(pointsRepository.settleFrozen(1L, 20)).thenReturn(0);

        assertFalse(service.refundReward(1L, 300L, 20, "张三"));
        verify(pointsRepository, never()).insertRecord(any(PointsRecord.class));
    }

    @Test
    @DisplayName("amount<=0 两方法直接 true 且不触库")
    void nonPositiveAmountSkipsDb() {
        assertTrue(service.revokeSettle(1L, "张三", 100L, 0, "零扣回"));
        assertTrue(service.revokeSettle(1L, "张三", 100L, -5, "负扣回"));
        assertTrue(service.grantReward(2L, "李四", "QA_ASK", 200L, 0, "零发放"));
        assertTrue(service.grantReward(2L, "李四", "QA_ASK", 200L, -1, "负发放"));
        verifyNoInteractions(pointsRepository);
    }

    @Test
    @DisplayName("账户不存在时 revokeSettle 先补建账户再扣减")
    void revokeEnsuresAccountWhenMissing() {
        when(pointsRepository.countAccountByUserId(3L)).thenReturn(0L);
        when(pointsRepository.debitAvailable(3L, 10)).thenReturn(1);
        when(pointsRepository.findAccountByUserId(3L)).thenReturn(account(-10));

        assertTrue(service.revokeSettle(3L, "王五", 300L, 10, "采纳更换扣回"));

        ArgumentCaptor<PointsAccount> accountCaptor = ArgumentCaptor.forClass(PointsAccount.class);
        verify(pointsRepository).insertAccount(accountCaptor.capture());
        assertEquals(3L, accountCaptor.getValue().getUserId());
        assertEquals("王五", accountCaptor.getValue().getUserName());
        verify(pointsRepository).debitAvailable(3L, 10);
        verify(pointsRepository).insertRecord(any(PointsRecord.class));
    }

    private static PointsAccount account(int availablePoints) {
        return PointsAccount.builder()
                .userId(1L)
                .totalPoints(availablePoints)
                .frozenPoints(0)
                .availablePoints(availablePoints)
                .build();
    }
}
