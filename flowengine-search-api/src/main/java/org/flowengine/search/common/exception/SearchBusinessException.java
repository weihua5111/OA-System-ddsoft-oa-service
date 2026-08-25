package org.flowengine.search.common.exception;

import lombok.Getter;

/**
 * 搜索业务异常
 *
 * @author 陈伟华
 */
@Getter
public class SearchBusinessException extends RuntimeException {

    private final String code;

    public SearchBusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public SearchBusinessException(String message) {
        super(message);
        this.code = "SEARCH_ERROR";
    }
}
