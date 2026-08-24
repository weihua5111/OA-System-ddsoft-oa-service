package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.AddressSetting;

import java.util.List;

/**
 * 通讯录整体配置服务
 *
 * @author 陈伟华
 */
public interface AddressSettingService {

    /** 查询全部 4 个 key 配置 */
    List<AddressSetting> listAll();

    /** 单 key 查询 */
    AddressSetting getByConfigKey(String configKey);

    /** 单条保存（id 非空更新，否则新增） */
    boolean save(AddressSetting entity);

    /** 全量 4 个 key 一次保存（事务） */
    boolean saveAll(List<AddressSetting> list);
}