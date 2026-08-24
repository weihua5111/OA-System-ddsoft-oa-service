package org.flowengine.common.mybatis.annotation;

import java.lang.annotation.*;

/**
 * 数据权限注解
 *
 * @author flowengine
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataColumn {

    String[] key() default "deptName";

    String[] value() default "dept_id";

    String permission() default "";
}
