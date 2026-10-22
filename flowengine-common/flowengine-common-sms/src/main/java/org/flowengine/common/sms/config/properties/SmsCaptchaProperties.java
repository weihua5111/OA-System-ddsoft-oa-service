package org.flowengine.common.sms.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 短信验证码配置
 *
 * <p>20261020-chenweihua-新增。</p>
 *
 * <p>配合 {@code sms4j.configs.<configId>} 使用：configId 指向 sms4j 里的那套
 * 供应商配置（accessKey / 签名 / 模板），本类只管「用哪一套、模板是哪个、码几位」。</p>
 *
 * <p>默认 {@code enabled=false}：短信需要真实的服务商账号、签名与模板，
 * 没配就开只会产生发送失败的噪音；配置齐了再打开即可。</p>
 *
 * @author chenweihua
 * @date 2026-10-20
 */
@Data
@ConfigurationProperties(prefix = "captcha.sms")
public class SmsCaptchaProperties {

    /**
     * 是否启用短信验证码
     */
    private boolean enabled = false;

    /**
     * 使用 sms4j 中的哪套供应商配置，对应 {@code sms4j.configs.<configId>}
     * <p>留空则取 sms4j 里的第一套配置。</p>
     */
    private String configId = "config1";

    /**
     * 短信模板 ID
     * <p>为空时走供应商的「通用短信」接口，短信内容由供应商侧模板决定。</p>
     */
    private String templateId;

    /**
     * 验证码位数
     */
    private int codeLength = 4;
}
