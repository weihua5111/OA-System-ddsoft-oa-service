package org.flowengine.common.sms.core;

import cn.hutool.core.util.DesensitizedUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.sms4j.api.SmsBlend;
import org.dromara.sms4j.api.entity.SmsResponse;
import org.dromara.sms4j.core.factory.SmsFactory;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.sms.config.properties.SmsCaptchaProperties;

import java.util.LinkedHashMap;

/**
 * 短信发送器
 *
 * <p>20261020-chenweihua-新增。</p>
 *
 * <p>把 SMS4J 的调用细节收在一处：业务侧只管「发个验证码」，
 * 供应商配置的取法、模板选择、成功判定都在这里。</p>
 *
 * @author chenweihua
 * @date 2026-10-20
 */
@Slf4j
@RequiredArgsConstructor
public class SmsCaptchaSender {

    private final SmsCaptchaProperties properties;

    /**
     * 短信验证码功能是否启用
     */
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    /**
     * 验证码位数
     */
    public int getCodeLength() {
        return properties.getCodeLength();
    }

    /**
     * 发送短信验证码
     *
     * @param phone 手机号
     * @param code 验证码
     * @throws ServiceException 发送失败时抛出，调用方据此把已写入的验证码作废
     */
    public void sendCaptcha(String phone, String code) {
        String configId = properties.getConfigId();
        SmsBlend blend = StringUtils.hasText(configId)
                ? SmsFactory.getSmsBlend(configId)
                : SmsFactory.getSmsBlend();
        if (blend == null) {
            // 配置项名不存在（不是「服务商拒绝」，是压根没配这一套）
            throw new ServiceException("短信服务未配置，请检查 sms4j.configs." + configId);
        }

        LinkedHashMap<String, String> data = new LinkedHashMap<>();
        data.put("code", code);

        SmsResponse response;
        if (StringUtils.hasText(properties.getTemplateId())) {
            response = blend.sendMessage(phone, properties.getTemplateId(), data);
        } else {
            response = blend.sendMessage(phone, data);
        }

        if (response == null || !response.isSuccess()) {
            throw new ServiceException("短信发送失败"
                    + (response == null ? "" : ": " + response.getData()));
        }
        log.info("[smsCode] 短信验证码已发送: configId={}, phone={}",
                blend.getConfigId(), DesensitizedUtil.mobilePhone(phone));
    }
}
