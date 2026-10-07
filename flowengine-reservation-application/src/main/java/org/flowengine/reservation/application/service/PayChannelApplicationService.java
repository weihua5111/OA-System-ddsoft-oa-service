package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.api.vo.PayChannelVO;
import org.flowengine.reservation.domain.entity.FeRsvPayChannel;
import org.flowengine.reservation.domain.repository.FeRsvPayChannelRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 支付渠道配置应用服务。
 * 20261007-chenweihua：P2-26。本服务是<b>唯一</b>允许把支付渠道实体转成 VO 的地方，
 * 转换时强制抹掉敏感字段——DDL 要求「任何 VO 不得回传原值」，
 * 靠每个 Controller 作者自觉脱敏迟早会漏一处，所以收口到这一处。
 */
@Service
@RequiredArgsConstructor
public class PayChannelApplicationService {

    private final FeRsvPayChannelRepository channelRepository;

    /** 掩码保留的首尾长度 */
    private static final int MASK_PREFIX = 4;
    private static final int MASK_SUFFIX = 4;

    /**
     * 列出全部启用渠道（已脱敏）。
     *
     * @return 渠道视图列表
     */
    public List<PayChannelVO> listEnabled() {
        return toVoList(channelRepository.listEnabled());
    }

    /**
     * 按渠道类型取启用渠道，供支付下单时挑选渠道。
     *
     * @param channel 渠道类型
     * @return 渠道视图列表，按优先级升序
     */
    public List<PayChannelVO> listEnabledByChannel(String channel) {
        return toVoList(channelRepository.listEnabledByChannel(channel));
    }

    /**
     * 查单个渠道（已脱敏）。
     *
     * @param id 渠道主键
     * @return 渠道视图；不存在或已删除返回 null
     */
    public PayChannelVO get(Long id) {
        return toVo(channelRepository.selectById(id));
    }

    /**
     * 分页查渠道（已脱敏）。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param channel  渠道类型，为空则不限
     * @param enabled  启用状态，为空则不限
     * @param keyword  名称模糊匹配，为空则不限
     * @return 分页结果，records 已脱敏
     */
    public PageResultVO<PayChannelVO> page(Integer pageNum, Integer pageSize, String channel, String enabled, String keyword) {
        // 夹逼上下界而非直接透传：前端传 0 或负数会让分页插件抛异常或返回全量数据，
        // 传超大值则一次性把整表拉进内存
        int page = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvPayChannel> result = channelRepository.selectPage(new Page<>(page, size), channel, enabled, keyword);
        return PageResultVO.of(toVoList(result.getRecords()), result.getTotal(), page, size);
    }

    /**
     * 新增渠道。
     *
     * @param channel 渠道实体
     * @return 渠道主键
     */
    public Long create(FeRsvPayChannel channel) {
        validate(channel);
        applyDefaults(channel);
        return channelRepository.insert(channel);
    }

    /**
     * 更新渠道。
     *
     * <p><b>敏感字段为空时保留原值</b>：编辑页回显的是掩码不是明文，
     * 用户不改证书路径时提交上来的就是空值。若直接整行覆盖，
     * 一次「改个备注」就会把已配好的证书路径清空——
     * 而用户界面上看备注明明改成功了，几周后证书过期才发现证书没了。
     *
     * @param channel 渠道实体，必须带 id
     * @return 影响行数
     */
    public int update(FeRsvPayChannel channel) {
        if (channel == null || channel.getId() == null) {
            return 0;
        }
        validate(channel);
        FeRsvPayChannel existing = channelRepository.selectById(channel.getId());
        if (existing == null) {
            // 目标不存在时不能返回 0 让调用方以为「更新成功但没变化」，语义上应是明确的失败
            throw new IllegalArgumentException("支付渠道不存在或已删除");
        }
        keepSensitiveIfAbsent(channel, existing);
        return channelRepository.update(channel);
    }

    /**
     * 逻辑删除渠道。
     *
     * @param id 渠道主键
     * @return 影响行数
     */
    public int delete(Long id) {
        return channelRepository.deleteById(id);
    }

    /**
     * 选一个可用渠道：指定类型下优先级最高、且金额达标的那个。
     *
     * <p>金额不达标的渠道要被跳过而不是直接报错：用户充值 5 元时只有某渠道起付 100 元，
     * 正确表现是那渠道不出现在可选列表里，其余渠道照常可用。
     *
     * @param channel 渠道类型
     * @param amount  支付金额
     * @return 选中渠道，不存在可用渠道返回 null
     */
    public FeRsvPayChannel pick(String channel, BigDecimal amount) {
        for (FeRsvPayChannel candidate : channelRepository.listEnabledByChannel(channel)) {
            BigDecimal min = candidate.getMinAmount();
            if (min != null && amount != null && amount.compareTo(min) < 0) {
                continue;
            }
            return candidate;
        }
        return null;
    }

    /**
     * 敏感字段为空时沿用库中原值。
     */
    private void keepSensitiveIfAbsent(FeRsvPayChannel target, FeRsvPayChannel existing) {
        if (isBlank(target.getMerchantNo())) {
            target.setMerchantNo(existing.getMerchantNo());
        }
        if (isBlank(target.getAppId())) {
            target.setAppId(existing.getAppId());
        }
        if (isBlank(target.getCertPath())) {
            target.setCertPath(existing.getCertPath());
        }
        if (isBlank(target.getPrivateKeyPath())) {
            target.setPrivateKeyPath(existing.getPrivateKeyPath());
        }
    }

    /**
     * 必填项校验。
     *
     * <p>渠道类型只校验非空不校验枚举：枚举表在前端维护，
     * 后端硬编一份白名单会在前端新增渠道类型时把合法请求打回，
     * 而「打回」的表现是保存失败，排查成本远高于多存一个未知类型。
     */
    private void validate(FeRsvPayChannel channel) {
        if (channel == null) {
            throw new IllegalArgumentException("支付渠道不能为空");
        }
        if (isBlank(channel.getName())) {
            throw new IllegalArgumentException("渠道名称不能为空");
        }
        if (isBlank(channel.getChannel())) {
            throw new IllegalArgumentException("渠道类型不能为空");
        }
        if (channel.getFeeRate() != null && channel.getFeeRate().signum() < 0) {
            throw new IllegalArgumentException("费率不能为负数");
        }
        if (channel.getMinAmount() != null && channel.getMinAmount().signum() < 0) {
            throw new IllegalArgumentException("起付金额不能为负数");
        }
    }

    /**
     * 补默认值。
     *
     * <p>sandbox 默认沙箱、enabled 默认停用、priority 默认 0：
     * 新建渠道若默认启用且默认生产，配错商户号就会直接收真钱。
     */
    private void applyDefaults(FeRsvPayChannel channel) {
        if (channel.getSandbox() == null) {
            channel.setSandbox("1");
        }
        if (channel.getEnabled() == null) {
            channel.setEnabled("0");
        }
        if (channel.getRefundSupport() == null) {
            channel.setRefundSupport("0");
        }
        if (channel.getPriority() == null) {
            channel.setPriority(0);
        }
        if (channel.getFeeRate() == null) {
            channel.setFeeRate(BigDecimal.ZERO);
        }
        if (channel.getMinAmount() == null) {
            channel.setMinAmount(BigDecimal.ZERO);
        }
    }

    private List<PayChannelVO> toVoList(List<FeRsvPayChannel> channels) {
        return channels.stream().map(this::toVo).toList();
    }

    /**
     * 实体转视图，抹掉敏感字段。
     */
    private PayChannelVO toVo(FeRsvPayChannel channel) {
        if (channel == null) {
            return null;
        }
        PayChannelVO vo = new PayChannelVO();
        vo.setId(channel.getId());
        vo.setName(channel.getName());
        vo.setChannel(channel.getChannel());
        vo.setMerchantNoMask(mask(channel.getMerchantNo()));
        vo.setAppIdMask(mask(channel.getAppId()));
        vo.setCertConfigured(!isBlank(channel.getCertPath()));
        vo.setPrivateKeyConfigured(!isBlank(channel.getPrivateKeyPath()));
        vo.setApiUrl(channel.getApiUrl());
        vo.setNotifyUrl(channel.getNotifyUrl());
        vo.setMinAmount(channel.getMinAmount());
        vo.setFeeRate(channel.getFeeRate());
        vo.setSettleAccount(channel.getSettleAccount());
        vo.setRefundSupport(channel.getRefundSupport());
        vo.setPriority(channel.getPriority());
        vo.setSandbox(channel.getSandbox());
        vo.setEnabled(channel.getEnabled());
        vo.setRemark(channel.getRemark());
        vo.setCreateTime(channel.getCreateTime());
        vo.setUpdateTime(channel.getUpdateTime());
        return vo;
    }

    /**
     * 掩码：保留首尾各 4 位，中间用星号，长度不足则整体打码。
     *
     * <p>整体打码而不是原样回传：商户号短到 8 位时，
     * 保留首 4 尾 4 等于全露出。
     */
    private String mask(String value) {
        if (isBlank(value)) {
            return null;
        }
        if (value.length() <= MASK_PREFIX + MASK_SUFFIX) {
            return "*".repeat(value.length());
        }
        return value.substring(0, MASK_PREFIX)
                + "****"
                + value.substring(value.length() - MASK_SUFFIX);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
