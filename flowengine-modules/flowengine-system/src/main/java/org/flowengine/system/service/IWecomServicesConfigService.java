package org.flowengine.system.service;

import org.flowengine.system.domain.bo.WecomServicesConfigBo;
import org.flowengine.system.domain.vo.WecomServicesConfigVo;

/**
 * 企业微信服务页配置服务。
 */
public interface IWecomServicesConfigService {

    /** 读取整份配置；无记录时返回全空值 */
    WecomServicesConfigVo get();

    /** 整体保存，保存即生效 */
    void save(WecomServicesConfigBo bo);
}
