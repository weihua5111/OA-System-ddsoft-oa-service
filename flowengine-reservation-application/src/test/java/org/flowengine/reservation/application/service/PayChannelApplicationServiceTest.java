package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.api.vo.PayChannelVO;
import org.flowengine.reservation.domain.entity.FeRsvPayChannel;
import org.flowengine.reservation.domain.repository.FeRsvPayChannelRepository;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 支付渠道配置测试。
 * 20261007-chenweihua：重点验脱敏——DDL 要求「任何 VO 不得回传原值」，
 * 以及编辑时敏感字段为空要保留原值（编辑页回显的是掩码不是明文）。
 */
@Tag("dev")
@DisplayName("支付渠道配置与敏感字段脱敏")
class PayChannelApplicationServiceTest {

    private PayChannelApplicationService service;
    private List<FeRsvPayChannel> channels;

    @BeforeEach
    void setUp() {
        channels = new ArrayList<>();
        service = new PayChannelApplicationService(new StubRepository());
    }

    // ---------- 脱敏 ----------

    @Test
    @DisplayName("VO 中不存在敏感字段本身")
    void voHasNoSensitiveField() {
        // 用反射钉住：字段名写错或被误加回来时立刻失败。
        // 断言「值是 null」不够——字段还在的话将来加个 getter 就又泄露了
        List<String> fieldNames = new ArrayList<>();
        for (var field : PayChannelVO.class.getDeclaredFields()) {
            fieldNames.add(field.getName());
        }
        assertFalse(fieldNames.contains("merchantNo"));
        assertFalse(fieldNames.contains("appId"));
        assertFalse(fieldNames.contains("certPath"));
        assertFalse(fieldNames.contains("privateKeyPath"));
    }

    @Test
    @DisplayName("商户号只回传掩码")
    void merchantNoMasked() {
        channels.add(channel(1L, "wechat", "190012345678", "wxabc123", "/certs/apiclient.pem", "/certs/apiclient_key.pem"));
        PayChannelVO vo = service.get(1L);
        assertEquals("1900****5678", vo.getMerchantNoMask());
    }

    @Test
    @DisplayName("短商户号整体打码而非露首尾")
    void shortValueFullyMasked() {
        // 8 位商户号保留首 4 尾 4 等于全露出来，等于没打码
        channels.add(channel(1L, "wechat", "12345678", null, null, null));
        assertEquals("********", service.get(1L).getMerchantNoMask());
    }

    @Test
    @DisplayName("恰好 8 位的值也整体打码")
    void exactlyEightCharsMasked() {
        channels.add(channel(1L, "alipay", "20210001", null, null, null));
        assertEquals("********", service.get(1L).getMerchantNoMask());
    }

    @Test
    @DisplayName("9 位值保留首尾各 4 位")
    void nineCharsKeepsEdges() {
        channels.add(channel(1L, "alipay", "202100010", null, null, null));
        assertEquals("2021****0010", service.get(1L).getMerchantNoMask());
    }

    @Test
    @DisplayName("未配置的敏感项掩码为 null 而非空串")
    void absentSensitiveIsNull() {
        channels.add(channel(1L, "offline", null, null, null, null));
        PayChannelVO vo = service.get(1L);
        assertNull(vo.getMerchantNoMask());
        assertNull(vo.getAppIdMask());
    }

    @Test
    @DisplayName("证书与私钥只回是否已配置不回路径")
    void certOnlyReturnsConfiguredFlag() {
        channels.add(channel(1L, "wechat", "190012345678", "wxabc", "/certs/apiclient.pem", null));
        PayChannelVO vo = service.get(1L);
        assertTrue(vo.getCertConfigured());
        // 路径本身也是敏感项：它能暴露服务器目录结构
        assertFalse(vo.getPrivateKeyConfigured());
    }

    @Test
    @DisplayName("非敏感字段原样回传")
    void nonSensitiveFieldsPassedThrough() {
        FeRsvPayChannel channel = channel(1L, "wechat", "190012345678", "wx", "/c.pem", "/k.pem");
        channel.setApiUrl("https://api.mch.weixin.qq.com");
        channel.setFeeRate(new BigDecimal("0.0060"));
        channels.add(channel);
        PayChannelVO vo = service.get(1L);
        // 配置错了要能查出来，所以网关地址不能脱敏
        assertEquals("https://api.mch.weixin.qq.com", vo.getApiUrl());
        assertEquals(new BigDecimal("0.0060"), vo.getFeeRate());
    }

    // ---------- 实体自身行为 ----------

    @Test
    @DisplayName("sandbox 为空按沙箱处理")
    void nullSandboxTreatedAsSandbox() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setSandbox(null);
        // 没配开关时宁可走沙箱，也不能默认收真钱
        assertTrue(channel.sandboxMode());
    }

    @Test
    @DisplayName("sandbox=0 才是生产")
    void zeroSandboxIsProduction() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setSandbox("0");
        assertFalse(channel.sandboxMode());
    }

    @Test
    @DisplayName("手续费按分四舍五入")
    void feeRoundedToCent() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setFeeRate(new BigDecimal("0.0060"));
        // 100.01 * 0.006 = 0.60006 → 0.60
        assertEquals(new BigDecimal("0.60"), channel.feeOf(new BigDecimal("100.01")));
    }

    @Test
    @DisplayName("金额或费率为空时手续费为 0")
    void feeZeroWhenInputMissing() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setFeeRate(new BigDecimal("0.0060"));
        assertEquals(BigDecimal.ZERO, channel.feeOf(null));
        channel.setFeeRate(null);
        assertEquals(BigDecimal.ZERO, channel.feeOf(new BigDecimal("100")));
    }

    // ---------- 新增 ----------

    @Test
    @DisplayName("新增时补齐默认值")
    void createAppliesDefaults() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setName("微信支付");
        channel.setChannel("wechat");
        channel.setId(100L);
        channels.add(channel);
        service.create(channel);
        // 默认沙箱 + 默认停用：新建渠道若默认生产且默认启用，配错商户号就直接收真钱
        assertEquals("1", channel.getSandbox());
        assertEquals("0", channel.getEnabled());
        assertEquals("0", channel.getRefundSupport());
        assertEquals(0, channel.getPriority());
    }

    @Test
    @DisplayName("名称为空时拒绝新增")
    void createRejectsBlankName() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setChannel("wechat");
        assertThrows(IllegalArgumentException.class, () -> service.create(channel));
    }

    @Test
    @DisplayName("渠道类型为空时拒绝新增")
    void createRejectsBlankChannel() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setName("微信支付");
        assertThrows(IllegalArgumentException.class, () -> service.create(channel));
    }

    @Test
    @DisplayName("费率为负时拒绝新增")
    void createRejectsNegativeFee() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setName("微信支付");
        channel.setChannel("wechat");
        channel.setFeeRate(new BigDecimal("-0.01"));
        assertThrows(IllegalArgumentException.class, () -> service.create(channel));
    }

    @Test
    @DisplayName("起付金额为负时拒绝新增")
    void createRejectsNegativeMinAmount() {
        FeRsvPayChannel channel = new FeRsvPayChannel();
        channel.setName("微信支付");
        channel.setChannel("wechat");
        channel.setMinAmount(new BigDecimal("-1"));
        assertThrows(IllegalArgumentException.class, () -> service.create(channel));
    }

    // ---------- 编辑 ----------

    @Test
    @DisplayName("编辑时敏感字段为空则保留原值")
    void updateKeepsSensitiveWhenAbsent() {
        FeRsvPayChannel existing = channel(1L, "wechat", "190012345678", "wxabc", "/certs/a.pem", "/certs/k.pem");
        channels.add(existing);
        // 编辑页回显的是掩码，用户不改证书时提交上来的敏感字段就是空
        FeRsvPayChannel patch = new FeRsvPayChannel();
        patch.setId(1L);
        patch.setName("微信支付-改名");
        patch.setChannel("wechat");
        service.update(patch);
        // 关键：一次「改个备注」不该把已配好的证书路径清空
        assertEquals("190012345678", existing.getMerchantNo());
        assertEquals("/certs/a.pem", existing.getCertPath());
        assertEquals("/certs/k.pem", existing.getPrivateKeyPath());
        assertEquals("微信支付-改名", existing.getName());
    }

    @Test
    @DisplayName("编辑时填了新值则覆盖原值")
    void updateOverridesWhenProvided() {
        FeRsvPayChannel existing = channel(1L, "wechat", "190012345678", "wxabc", "/certs/a.pem", "/certs/k.pem");
        channels.add(existing);
        FeRsvPayChannel patch = new FeRsvPayChannel();
        patch.setId(1L);
        patch.setName("微信支付");
        patch.setChannel("wechat");
        patch.setMerchantNo("190099999999");
        service.update(patch);
        assertEquals("190099999999", existing.getMerchantNo());
        // 只覆盖传入的那一项，其余保持不变
        assertEquals("wxabc", existing.getAppId());
    }

    @Test
    @DisplayName("编辑不存在的渠道时明确报错而非静默返回 0")
    void updateUnknownChannelThrows() {
        FeRsvPayChannel patch = new FeRsvPayChannel();
        patch.setId(999L);
        patch.setName("x");
        patch.setChannel("wechat");
        // 返回 0 会让调用方以为「更新成功但没变化」，排查成本高得多
        assertThrows(IllegalArgumentException.class, () -> service.update(patch));
    }

    @Test
    @DisplayName("编辑时 id 为空直接返回 0")
    void updateWithoutIdReturnsZero() {
        assertEquals(0, service.update(new FeRsvPayChannel()));
    }

    // ---------- 选渠道 ----------

    @Test
    @DisplayName("按优先级选中第一个可用渠道")
    void pickByPriority() {
        channels.add(channel(1L, "wechat", "m1", null, null, null));
        FeRsvPayChannel second = channel(2L, "wechat", "m2", null, null, null);
        second.setPriority(5);
        channels.add(second);
        assertEquals(1L, service.pick("wechat", new BigDecimal("10")).getId());
    }

    @Test
    @DisplayName("金额低于起付时跳过该渠道")
    void pickSkipsBelowMinAmount() {
        FeRsvPayChannel high = channel(1L, "wechat", "m1", null, null, null);
        high.setMinAmount(new BigDecimal("100"));
        channels.add(high);
        FeRsvPayChannel low = channel(2L, "wechat", "m2", null, null, null);
        low.setMinAmount(new BigDecimal("1"));
        channels.add(low);
        // 充值 5 元时起付 100 的那个不该被选中，但其余渠道照常可用
        assertEquals(2L, service.pick("wechat", new BigDecimal("5")).getId());
    }

    @Test
    @DisplayName("全部渠道金额都不达标时返回 null")
    void pickReturnsNullWhenNoneUsable() {
        FeRsvPayChannel high = channel(1L, "wechat", "m1", null, null, null);
        high.setMinAmount(new BigDecimal("100"));
        channels.add(high);
        assertNull(service.pick("wechat", new BigDecimal("5")));
    }

    @Test
    @DisplayName("金额恰好等于起付金额时可选")
    void pickAcceptsExactMinAmount() {
        FeRsvPayChannel channel = channel(1L, "wechat", "m1", null, null, null);
        channel.setMinAmount(new BigDecimal("100"));
        channels.add(channel);
        assertNotNull(service.pick("wechat", new BigDecimal("100")));
    }

    @Test
    @DisplayName("渠道类型为空时无可选渠道")
    void pickWithBlankChannel() {
        channels.add(channel(1L, "wechat", "m1", null, null, null));
        assertNull(service.pick("", new BigDecimal("10")));
    }

    // ---------- 查询 ----------

    @Test
    @DisplayName("查不存在的渠道返回 null")
    void getUnknownReturnsNull() {
        assertNull(service.get(999L));
    }

    @Test
    @DisplayName("列表输出的每一项都已脱敏")
    void listAllMasked() {
        channels.add(channel(1L, "wechat", "190012345678", "wx", "/c.pem", "/k.pem"));
        List<PayChannelVO> list = service.listEnabled();
        assertEquals(1, list.size());
        assertEquals("1900****5678", list.get(0).getMerchantNoMask());
    }

    @Test
    @DisplayName("分页输出的 records 已脱敏")
    void pageRecordsMasked() {
        channels.add(channel(1L, "wechat", "190012345678", "wx", "/c.pem", "/k.pem"));
        PageResultVO<PayChannelVO> page = service.page(1, 10, null, null, null);
        assertEquals(1, page.getRows().size());
        assertEquals("1900****5678", page.getRows().get(0).getMerchantNoMask());
    }

    @Test
    @DisplayName("分页参数越界时夹逼到合法范围")
    void pageClampsIllegalParams() {
        channels.add(channel(1L, "wechat", "190012345678", "wx", "/c.pem", "/k.pem"));
        // 前端传 0 或超大值时不能让分页插件抛异常或把整表拉进内存
        PageResultVO<PayChannelVO> zero = service.page(0, 0, null, null, null);
        assertEquals(1, zero.getPageNum());
        assertEquals(20, zero.getPageSize());
        PageResultVO<PayChannelVO> huge = service.page(1, 99999, null, null, null);
        assertEquals(200, huge.getPageSize());
    }

    // ---------- 替身 ----------

    private FeRsvPayChannel channel(Long id, String channel, String merchantNo, String appId,
                                     String certPath, String privateKeyPath) {
        FeRsvPayChannel entity = new FeRsvPayChannel();
        entity.setId(id);
        entity.setName("渠道" + id);
        entity.setChannel(channel);
        entity.setMerchantNo(merchantNo);
        entity.setAppId(appId);
        entity.setCertPath(certPath);
        entity.setPrivateKeyPath(privateKeyPath);
        entity.setEnabled("1");
        entity.setDelFlag("0");
        return entity;
    }

    private class StubRepository implements FeRsvPayChannelRepository {

        @Override
        public FeRsvPayChannel selectById(Long id) {
            return channels.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvPayChannel> listEnabled() {
            return channels.stream().filter(c -> "1".equals(c.getEnabled())).toList();
        }

        @Override
        public List<FeRsvPayChannel> listEnabledByChannel(String channel) {
            return channels.stream()
                    .filter(c -> "1".equals(c.getEnabled()) && c.getChannel().equals(channel))
                    .sorted((a, b) -> {
                        int pa = a.getPriority() == null ? 0 : a.getPriority();
                        int pb = b.getPriority() == null ? 0 : b.getPriority();
                        return pa != pb ? Integer.compare(pa, pb) : Long.compare(a.getId(), b.getId());
                    })
                    .toList();
        }

        @Override
        public IPage<FeRsvPayChannel> selectPage(IPage<FeRsvPayChannel> page, String channel, String enabled, String keyword) {
            // 整行覆盖：update 传进来的实体就是库里的那一份（真实实现是 MyBatis 的 updateById）
            Page<FeRsvPayChannel> result = new Page<>(1, 10, channels.size());
            result.setRecords(channels);
            return result;
        }

        @Override
        public Long insert(FeRsvPayChannel channel) {
            channels.add(channel);
            return channel.getId();
        }

        @Override
        public int update(FeRsvPayChannel channel) {
            for (int i = 0; i < channels.size(); i++) {
                if (!channels.get(i).getId().equals(channel.getId())) {
                    continue;
                }
                // 逐字段合并，如实模拟 MyBatis updateById 只更新非空字段的行为：
                // 若这里整体替换，测试里 channels.get(0) 拿到的是新对象而非库中原对象，
                // 「保留原值」这类断言就会因为对象换了而假通过
                FeRsvPayChannel stored = channels.get(i);
                if (channel.getName() != null) {
                    stored.setName(channel.getName());
                }
                if (channel.getMerchantNo() != null) {
                    stored.setMerchantNo(channel.getMerchantNo());
                }
                if (channel.getAppId() != null) {
                    stored.setAppId(channel.getAppId());
                }
                if (channel.getCertPath() != null) {
                    stored.setCertPath(channel.getCertPath());
                }
                if (channel.getPrivateKeyPath() != null) {
                    stored.setPrivateKeyPath(channel.getPrivateKeyPath());
                }
                return 1;
            }
            return 0;
        }

        @Override
        public int deleteById(Long id) {
            channels.removeIf(c -> c.getId().equals(id));
            return 1;
        }
    }
}
