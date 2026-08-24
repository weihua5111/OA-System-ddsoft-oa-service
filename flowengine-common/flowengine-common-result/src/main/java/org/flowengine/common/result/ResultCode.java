package org.flowengine.common.result;

import java.io.Serializable;

/**
 * Result Code - 统一结果码接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ResultCode {

    /**
     * 获取结果码
     */
    int getCode();

    /**
     * 获取结果消息
     */
    String getMsg();

}
