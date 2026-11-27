package org.flowengine.community.application.community.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.community.infrastructure.community.mapper.PointsAccountMapper;
import org.flowengine.community.infrastructure.community.mapper.PointsRecordMapper;
import org.flowengine.community.infrastructure.community.persistence.PointsAccountPO;
import org.flowengine.community.infrastructure.community.persistence.PointsRecordPO;
import org.junit.jupiter.api.BeforeAll;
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
 * <p>
 * 关键口径：revokeSettle 允许把余额扣成负数（转移策略，设计书 §4.4 已确认），
 * 流水 delta 为负且 bizType=QA_REVOKE；grantReward 流水 delta 为正；
 * amount&lt;=0 两方法均直接返回 true 且不触库。
 * <p>
 * 20261126-chenweihua
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class PointsServiceRevokeTest {

    /** 纯单测没有 MyBatis 运行时，手动注册实体列缓存，否则 LambdaQueryWrapper 解析不到列名 */
    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PointsAccountPO.class);
    }

    @Mock
    private PointsAccountMapper pointsAccountMapper;
    @Mock
    private PointsRecordMapper pointsRecordMapper;
    @InjectMocks
    private PointsService service;

    @Test
    @DisplayName("revokeSettle 扣可用并写 QA_REVOKE 负 delta 流水")
    void revokeWritesNegativeDeltaWithQaRevokeBizType() {
        when(pointsAccountMapper.selectCount(wrapperAny())).thenReturn(1L);
        when(pointsAccountMapper.debitAvailable(1L, 50)).thenReturn(1);
        when(pointsAccountMapper.selectOne(wrapperAny())).thenReturn(account(30));

        boolean ok = service.revokeSettle(1L, "张三", 100L, 50, "采纳更换扣回旧答主悬赏");

        assertTrue(ok);
        verify(pointsAccountMapper).debitAvailable(1L, 50);
        ArgumentCaptor<PointsRecordPO> captor = ArgumentCaptor.forClass(PointsRecordPO.class);
        verify(pointsRecordMapper).insert(captor.capture());
        PointsRecordPO rec = captor.getValue();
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
        when(pointsAccountMapper.selectCount(wrapperAny())).thenReturn(1L);
        when(pointsAccountMapper.debitAvailable(1L, 50)).thenReturn(1);
        when(pointsAccountMapper.selectOne(wrapperAny())).thenReturn(account(-20));

        boolean ok = service.revokeSettle(1L, "张三", 100L, 50, "采纳更换扣回");

        assertTrue(ok);
        ArgumentCaptor<PointsRecordPO> captor = ArgumentCaptor.forClass(PointsRecordPO.class);
        verify(pointsRecordMapper).insert(captor.capture());
        PointsRecordPO rec = captor.getValue();
        assertEquals(-50, rec.getDelta());
        assertEquals(-20, rec.getAfterPoints());
        assertEquals(30, rec.getBeforePoints());
    }

    @Test
    @DisplayName("grantReward 加可用并写正 delta 流水，bizType 透传")
    void grantWritesPositiveDelta() {
        when(pointsAccountMapper.selectCount(wrapperAny())).thenReturn(1L);
        when(pointsAccountMapper.creditToTotal(2L, 30)).thenReturn(1);
        when(pointsAccountMapper.selectOne(wrapperAny())).thenReturn(account(130));

        boolean ok = service.grantReward(2L, "李四", "QA_ACCEPTED", 200L, 30, "回答被采纳奖励");

        assertTrue(ok);
        verify(pointsAccountMapper).creditToTotal(2L, 30);
        ArgumentCaptor<PointsRecordPO> captor = ArgumentCaptor.forClass(PointsRecordPO.class);
        verify(pointsRecordMapper).insert(captor.capture());
        PointsRecordPO rec = captor.getValue();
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
        when(pointsAccountMapper.settleFrozen(1L, 20)).thenReturn(1);
        when(pointsAccountMapper.selectOne(wrapperAny())).thenReturn(account(100));

        boolean ok = service.refundReward(1L, 300L, 20, "张三");

        assertTrue(ok);
        verify(pointsAccountMapper).settleFrozen(1L, 20);
        verify(pointsAccountMapper, never()).debitFromFrozen(anyLong(), anyInt());
        ArgumentCaptor<PointsRecordPO> captor = ArgumentCaptor.forClass(PointsRecordPO.class);
        verify(pointsRecordMapper).insert(captor.capture());
        PointsRecordPO rec = captor.getValue();
        assertEquals("REWARD_REFUND", rec.getBizType());
        assertEquals(300L, rec.getRefId());
        assertEquals(0, rec.getDelta());
        assertEquals(100, rec.getAfterPoints());
    }

    @Test
    @DisplayName("refundReward frozen 不足（settleFrozen 影响 0 行）返回 false 且不写流水")
    void refundReturnsFalseWhenFrozenInsufficient() {
        when(pointsAccountMapper.settleFrozen(1L, 20)).thenReturn(0);

        assertFalse(service.refundReward(1L, 300L, 20, "张三"));
        verifyNoInteractions(pointsRecordMapper);
    }

    @Test
    @DisplayName("amount<=0 两方法直接 true 且不触库")
    void nonPositiveAmountSkipsDb() {
        assertTrue(service.revokeSettle(1L, "张三", 100L, 0, "零扣回"));
        assertTrue(service.revokeSettle(1L, "张三", 100L, -5, "负扣回"));
        assertTrue(service.grantReward(2L, "李四", "QA_ASK", 200L, 0, "零发放"));
        assertTrue(service.grantReward(2L, "李四", "QA_ASK", 200L, -1, "负发放"));
        verifyNoInteractions(pointsAccountMapper, pointsRecordMapper);
    }

    @Test
    @DisplayName("账户不存在时 revokeSettle 先补建账户再扣减")
    void revokeEnsuresAccountWhenMissing() {
        when(pointsAccountMapper.selectCount(wrapperAny())).thenReturn(0L);
        when(pointsAccountMapper.debitAvailable(3L, 10)).thenReturn(1);
        when(pointsAccountMapper.selectOne(wrapperAny())).thenReturn(account(-10));

        assertTrue(service.revokeSettle(3L, "王五", 300L, 10, "采纳更换扣回"));

        ArgumentCaptor<PointsAccountPO> accountCaptor = ArgumentCaptor.forClass(PointsAccountPO.class);
        verify(pointsAccountMapper).insert(accountCaptor.capture());
        assertEquals(3L, accountCaptor.getValue().getUserId());
        assertEquals("王五", accountCaptor.getValue().getUserName());
        verify(pointsAccountMapper).debitAvailable(3L, 10);
        verify(pointsRecordMapper).insert(any(PointsRecordPO.class));
    }

    /** BaseMapper 的 selectOne/selectCount 收 Wrapper<T>，裸 any() 会退化成 Object 而报 unchecked */
    private static <T> Wrapper<T> wrapperAny() {
        return any();
    }

    private static PointsAccountPO account(int availablePoints) {
        PointsAccountPO po = new PointsAccountPO();
        po.setUserId(1L);
        po.setTotalPoints(availablePoints);
        po.setFrozenPoints(0);
        po.setAvailablePoints(availablePoints);
        return po;
    }
}
