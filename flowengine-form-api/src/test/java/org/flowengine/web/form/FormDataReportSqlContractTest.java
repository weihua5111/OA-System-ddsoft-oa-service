package org.flowengine.web.form;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T1.3b 回归锁：动态表单数据查询必须指向真实落点。
 *
 * <p>这条线曾经同时踩了两个坑，且都不报错——表名按 {@code LIKE 'form_data_%'} 猜，
 * 而库里这个前缀一张表都没有；过滤列写 {@code BEGINTIME / BEGINUSER}，这两列全库不存在。
 * 结果是接口 HTTP 200、{@code data: []}，前端看着像「这个表单没数据」。
 *
 * <p>之所以断言 SQL 文本而不是跑查询：真实数据在 {@code fe_frm_fd_*} 动态表里，
 * 内容随环境变，跑不出稳定期望；而「指向了不存在的表/列」这件事本身是文本可判定的，
 * 一旦有人改回去，这里立刻红。
 */
@Tag("dev")
class FormDataReportSqlContractTest {

    private static String read(String relative) throws IOException {
        // 剥掉 XML 注释：注释里正写着「原先按 LIKE form_data_% 匹配」这段历史，
        // 不剥的话这条回归锁会禁掉对旧写法本身的说明，反而不利于后来者理解为什么不能改回去。
        return Files.readString(Path.of(relative)).replaceAll("(?s)<!--.*?-->", "");
    }

    @Test
    void 动态表查询不再引用不存在的审计列() throws IOException {
        String xml = read("src/main/resources/mapper/form/FormDesignMapper.xml").toUpperCase(Locale.ROOT);
        assertFalse(xml.contains("BEGINTIME"), "BEGINTIME 列全库不存在，明细查询应按 create_time 过滤");
        assertFalse(xml.contains("BEGINUSER"), "BEGINUSER 列全库不存在，明细查询应按 create_by 过滤");
    }

    @Test
    void 表发现走登记表而不是按前缀猜表名() throws IOException {
        String xml = read("src/main/resources/mapper/form/FormDesignMapper.xml");
        assertTrue(xml.contains("fe_frm_physical_table"),
                "表名必须来自权威登记表 fe_frm_physical_table，不能再 LIKE 猜前缀");
        assertFalse(xml.contains("form_data_%"),
                "form_data_* 是 MySQL 年代的旧命名，库里 0 张表");
    }

    @Test
    void 报表占位查询已整链删除() throws IOException {
        String xml = read("src/main/resources/mapper/form/FormDataReportMapper.xml");
        assertFalse(xml.contains("WHERE FALSE"),
                "占位语句会返回「成功的空数据」，属执行规范明令禁止的遮罩写法");
        assertFalse(xml.contains("CAST(NULL AS"),
                "空投影同上：前端无法与真实空态区分");
    }
}