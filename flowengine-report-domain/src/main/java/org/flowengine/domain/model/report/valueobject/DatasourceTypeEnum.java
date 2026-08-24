package org.flowengine.domain.model.report.valueobject;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 数据源类型枚举
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Getter
@AllArgsConstructor
public enum DatasourceTypeEnum {

    /**
     * 数据库
     */
    DATABASE("DATABASE", "数据库"),

    /**
     * API接口
     */
    API("API", "API接口"),

    /**
     * 文件
     */
    FILE("FILE", "文件数据");

    private final String code;
    private final String desc;

    public static DatasourceTypeEnum getByCode(String code) {
        for (DatasourceTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }

    public boolean isDatabase() {
        return this == DATABASE;
    }

    public boolean isApi() {
        return this == API;
    }

    public boolean isFile() {
        return this == FILE;
    }
}