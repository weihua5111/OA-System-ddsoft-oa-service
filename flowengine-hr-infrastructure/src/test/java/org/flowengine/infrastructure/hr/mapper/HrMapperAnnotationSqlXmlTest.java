package org.flowengine.infrastructure.hr.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilderFactory;
import java.lang.reflect.Method;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * 20261117-chenweihua：注解 SQL 的 XML 良构回归守卫。
 * MyBatis 把 @Select/@Update 等注解值当 XML 片段解析（MybatisMapperAnnotationBuilder），
 * 裸 &lt;（如 &lt;&gt; 不等值）会在启动期抛 SAXParseException 炸掉 mapper 注册——
 * 纯 mock 单测与 psql PREPARE 都察觉不到（前者不启动 Spring，后者只验 SQL 语法）。
 * 本用例对全部 hr @Mapper 的注解 SQL 包根元素后做 XML 解析，复现启动期解析路径。
 */
@Tag("dev")
class HrMapperAnnotationSqlXmlTest {

    private static final String BASE_PACKAGE = "org.flowengine.infrastructure.hr.mapper";

    @Test
    @DisplayName("全部 hr Mapper 注解 SQL 必须是良构 XML 片段（防裸 < 炸启动）")
    void annotationSqlMustBeWellFormedXml() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner =
            new ClassPathScanningCandidateComponentProvider(false) {
                @Override
                protected boolean isCandidateComponent(org.springframework.beans.factory.annotation.AnnotatedBeanDefinition beanDefinition) {
                    // Mapper 是接口，默认扫描器只收具体类会全部漏掉
                    return beanDefinition.getMetadata().isInterface() && beanDefinition.getMetadata().isIndependent();
                }
            };
        scanner.addIncludeFilter(new AnnotationTypeFilter(Mapper.class));
        Set<BeanDefinition> candidates = scanner.findCandidateComponents(BASE_PACKAGE);
        assertTrue(candidates.size() >= 2, "应至少扫到投影与 extension 写两个 Mapper，实际 " + candidates.size());

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        factory.setValidating(false);
        int checked = 0;
        for (BeanDefinition bd : candidates) {
            Class<?> clazz = Class.forName(bd.getBeanClassName());
            for (Method method : clazz.getMethods()) {
                checked += checkAnnotation(clazz, method, method.getAnnotation(Select.class) == null ? null : method.getAnnotation(Select.class).value(), factory);
                checked += checkAnnotation(clazz, method, method.getAnnotation(Update.class) == null ? null : method.getAnnotation(Update.class).value(), factory);
                checked += checkAnnotation(clazz, method, method.getAnnotation(Insert.class) == null ? null : method.getAnnotation(Insert.class).value(), factory);
                checked += checkAnnotation(clazz, method, method.getAnnotation(Delete.class) == null ? null : method.getAnnotation(Delete.class).value(), factory);
            }
        }
        assertTrue(checked > 0, "应至少解析一条注解 SQL，实际 0（扫描失效）");
    }

    private int checkAnnotation(Class<?> clazz, Method method, String[] sqlParts, DocumentBuilderFactory factory) {
        if (sqlParts == null || sqlParts.length == 0) {
            return 0;
        }
        String sql = String.join(" ", sqlParts);
        try {
            factory.newDocumentBuilder()
                .parse(new org.xml.sax.InputSource(new java.io.StringReader("<root>" + sql + "</root>")));
            return 1;
        } catch (SAXException e) {
            return fail(clazz.getSimpleName() + "#" + method.getName()
                + " 注解 SQL 非良构 XML（启动期会炸 mapper 注册）：裸 < 改 != 或 &lt;，裸 & 改 &amp;。"
                + e.getMessage());
        } catch (Exception e) {
            return fail(clazz.getSimpleName() + "#" + method.getName() + " XML 解析异常：" + e.getMessage());
        }
    }
}