package org.flowengine.common.oss.exception;

import java.io.Serial;

/**
 * OSS异常类
 *
 * @author 陈伟华
 */
public class OssException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public OssException(String msg) {
        super(msg);
    }

}
