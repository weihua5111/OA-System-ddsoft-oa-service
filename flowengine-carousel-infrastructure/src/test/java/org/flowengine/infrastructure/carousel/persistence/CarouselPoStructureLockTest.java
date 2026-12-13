package org.flowengine.infrastructure.carousel.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M4 carousel 批结构锁定：PO 的表映射与纯化前实体逐字一致（@TableId AUTO、imageCount exist=false、
 * 四个 fill 策略、@TableLogic 0/1），域实体不再携带任何 MyBatis-Plus 注解。
 */
@DisplayName("CAROUSEL 批 PO 表映射结构锁定")
@Tag("dev")
class CarouselPoStructureLockTest {

    static Stream<String> names() {
        return Stream.of("Carousel", "CarouselImage");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void PO表名主键与填充策略逐字一致(String name) throws Exception {
        Class<?> po = Class.forName("org.flowengine.infrastructure.carousel.persistence." + name + "PO");
        TableName tableName = po.getAnnotation(TableName.class);
        assertThat(tableName).isNotNull();
        assertThat(tableName.value()).isEqualTo("sys_" + (name.equals("Carousel") ? "carousel" : "carousel_image"));
        assertThat(tableName.autoResultMap()).isFalse();

        Field id = po.getDeclaredField("id");
        assertThat(id.getAnnotation(TableId.class).type()).isEqualTo(IdType.AUTO);

        Field createBy = po.getDeclaredField("createBy");
        assertThat(createBy.getAnnotation(TableField.class).fill()).isEqualTo(FieldFill.INSERT);
        Field createTime = po.getDeclaredField("createTime");
        assertThat(createTime.getAnnotation(TableField.class).fill()).isEqualTo(FieldFill.INSERT);
        Field updateBy = po.getDeclaredField("updateBy");
        assertThat(updateBy.getAnnotation(TableField.class).fill()).isEqualTo(FieldFill.INSERT_UPDATE);
        Field updateTime = po.getDeclaredField("updateTime");
        assertThat(updateTime.getAnnotation(TableField.class).fill()).isEqualTo(FieldFill.INSERT_UPDATE);

        Field delFlag = po.getDeclaredField("delFlag");
        TableLogic tableLogic = delFlag.getAnnotation(TableLogic.class);
        assertThat(tableLogic).isNotNull();
        assertThat(tableLogic.value()).isEqualTo("0");
        assertThat(tableLogic.delval()).isEqualTo("1");

        if ("Carousel".equals(name)) {
            Field imageCount = po.getDeclaredField("imageCount");
            assertThat(imageCount.getAnnotation(TableField.class).exist())
                    .as("imageCount 是列表统计字段，exist=false 列排除口径必须逐字承接").isFalse();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    void 域实体零MP注解(String name) throws Exception {
        Class<?> dom = Class.forName("org.flowengine.domain.model.carousel.entity." + name);
        assertNoMp(dom.getAnnotations());
        for (Field f : dom.getDeclaredFields()) {
            assertNoMp(f.getAnnotations());
        }
    }

    private static void assertNoMp(Annotation[] annotations) {
        for (Annotation a : annotations) {
            assertThat(a.annotationType().getName()).doesNotStartWith("com.baomidou");
        }
    }
}
