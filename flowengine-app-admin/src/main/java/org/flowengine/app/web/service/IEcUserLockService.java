package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.vo.EcUserLockVo;

/**
 * 用户锁屏服务接口
 */
public interface IEcUserLockService {

    /** 查询当前用户锁屏状态（无记录时返回未锁、未设密码） */
    EcUserLockVo getStatus();

    /** 设置/更换锁屏密码（BCrypt 哈希入库） */
    boolean setPassword(String password);

    /** 校验密码，返回 valid 布尔；失败累计 failCount */
    boolean verify(String password);

    /** 设置锁屏状态 */
    boolean setLock(boolean isLock);
}
