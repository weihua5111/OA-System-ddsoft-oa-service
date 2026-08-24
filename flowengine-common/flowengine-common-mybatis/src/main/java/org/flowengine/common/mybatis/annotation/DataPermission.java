package org.flowengine.common.mybatis.annotation;

/**
 * 数据权限组注解
 *
 * @author flowengine
 */
public @interface DataPermission {

    DataColumn[] value();

    String joinStr() default "";
}
