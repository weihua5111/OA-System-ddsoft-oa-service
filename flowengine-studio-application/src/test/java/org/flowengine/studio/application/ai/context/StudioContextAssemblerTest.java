package org.flowengine.studio.application.ai.context;

import org.flowengine.studio.application.ai.design.StudioDesignSystemPromptBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP1：上下文装配（段优先级 / 预算裁剪 / 统计 / 裁剪记录 / 确定性）单测。 */
@Tag("local")
class StudioContextAssemblerTest {

    private static StudioContextAssembler assembler(ContextProperties properties) {
        return new StudioContextAssembler(
                properties,
                ContextTestFixtures.catalog(),
                ContextTestFixtures.designSystem(),
                ContextTestFixtures.blocks(),
                ContextTestFixtures.examples(),
                new StudioDesignSystemPromptBuilder(),
                new PageSummaryBuilder());
    }

    @Test
    void defaultAssemblyIsDeterministicAndWithinBudget() {
        StudioContextAssembler assembler = assembler(new ContextProperties());
        ContextAssemblyRequest request = ContextTestFixtures.richRequest();
        ContextAssemblyResult first = assembler.assemble(request);
        ContextAssemblyResult second = assembler.assemble(request);
        assertEquals(first, second, "同一请求两次装配必须完全一致");
        assertTrue(first.withinBudget());
        assertTrue(first.totalChars() <= first.totalBudgetChars(), "总字符数不得超总预算");
        assertEquals(first.totalChars(), first.promptFragment().length());
        assertEquals(12000, first.totalBudgetChars());
        assertEquals((first.totalChars() + 3) / 4, first.estimatedTokens(), "估算 token=ceil(chars/4)");
        assertEquals(5, first.sections().size(), "应输出 5 段统计");
        for (ContextAssemblyResult.SectionStat stat : first.sections()) {
            assertTrue(stat.includedChars() <= stat.budgetChars(),
                    stat.section() + " 纳入长度不得超该段预算: " + stat.includedChars() + " > " + stat.budgetChars());
            assertEquals((stat.includedChars() + 3) / 4, stat.estimatedTokens());
        }
        assertTrue(first.catalogIndex().contains("Catalog 紧凑索引"));
        assertTrue(first.catalogDetail().contains("Catalog 命中详情"), first.catalogDetail());
        assertTrue(first.catalogDetail().contains("props:"), "命中详情应包含 propsSchema");
        assertTrue(first.designSystem().contains("设计系统"));
        assertTrue(first.pageSummary().contains("订单管理"), first.pageSummary());
        assertTrue(first.blockSummary().contains("block-table-list"), first.blockSummary());
        assertTrue(first.promptFragment().contains(first.catalogIndex()));
        assertTrue(first.promptFragment().contains(first.blockSummary()));
        assertNotNull(first.stat(ContextAssemblyResult.Section.CATALOG_INDEX));
    }

    @Test
    void tightTotalBudgetTrimsInPriorityOrderAndRecordsReasons() {
        ContextAssemblyRequest request = ContextTestFixtures.richRequest();
        ContextAssemblyResult fullResult = assembler(new ContextProperties()).assemble(request);
        int rawIndexChars = fullResult.stat(ContextAssemblyResult.Section.CATALOG_INDEX).rawChars();
        int tightBudget = rawIndexChars + 2 + 40;
        ContextProperties properties = new ContextProperties();
        properties.setTotalBudgetChars(tightBudget);
        StudioContextAssembler assembler = assembler(properties);
        ContextAssemblyResult result = assembler.assemble(request);
        assertEquals(result, assembler.assemble(request), "裁剪结果必须确定");
        assertTrue(result.withinBudget());
        assertTrue(result.totalChars() <= tightBudget, "总长应 <= " + tightBudget + ": " + result.totalChars());
        ContextAssemblyResult.SectionStat index = result.stat(ContextAssemblyResult.Section.CATALOG_INDEX);
        ContextAssemblyResult.SectionStat detail = result.stat(ContextAssemblyResult.Section.CATALOG_DETAIL);
        ContextAssemblyResult.SectionStat design = result.stat(ContextAssemblyResult.Section.DESIGN_SYSTEM);
        ContextAssemblyResult.SectionStat page = result.stat(ContextAssemblyResult.Section.PAGE_SUMMARY);
        ContextAssemblyResult.SectionStat block = result.stat(ContextAssemblyResult.Section.BLOCK_SUMMARY);
        assertTrue(index.includedChars() > 0, "Catalog 索引优先级最高应保留");
        assertTrue(detail.includedChars() > 0, "Catalog 详情次优先应部分保留");
        assertEquals(0, design.includedChars(), "总预算耗尽后设计系统应被裁掉");
        assertEquals(0, page.includedChars());
        assertEquals(0, block.includedChars());
        assertFalse(result.trims().isEmpty());
        assertTrue(result.trims().stream().anyMatch(trim ->
                        trim.section() == ContextAssemblyResult.Section.DESIGN_SYSTEM
                                && "TOTAL_BUDGET_EXHAUSTED".equals(trim.reason())),
                "预算耗尽应记录 TOTAL_BUDGET_EXHAUSTED: " + result.trims());
        assertTrue(result.trims().stream().anyMatch(trim ->
                        trim.section() == ContextAssemblyResult.Section.CATALOG_DETAIL
                                && "TOTAL_BUDGET_LIMIT".equals(trim.reason())),
                "总预算限制应记录 TOTAL_BUDGET_LIMIT: " + result.trims());
        assertFalse(result.promptFragment().contains("设计系统"));
    }

    @Test
    void sectionBudgetCapsApplyAndAreRecorded() {
        ContextProperties properties = new ContextProperties();
        properties.setTotalBudgetChars(20_000);
        properties.setCatalogIndexBudgetChars(120);
        properties.setCatalogDetailBudgetChars(150);
        properties.setDesignSystemBudgetChars(60);
        properties.setPageSummaryBudgetChars(80);
        properties.setBlockSummaryBudgetChars(60);
        StudioContextAssembler assembler = assembler(properties);
        ContextAssemblyResult result = assembler.assemble(ContextTestFixtures.richRequest());
        assertEquals(result, assembler.assemble(ContextTestFixtures.richRequest()));
        assertTrue(result.withinBudget());
        assertTrue(result.catalogIndex().length() <= 120);
        assertTrue(result.catalogDetail().length() <= 150);
        assertTrue(result.designSystem().length() <= 60);
        assertTrue(result.pageSummary().length() <= 80);
        assertTrue(result.blockSummary().length() <= 60);
        for (ContextAssemblyResult.SectionStat stat : result.sections()) {
            assertEquals(true, stat.trimmed(), stat.section() + " 段预算极小应发生裁剪");
            assertEquals("SECTION_BUDGET_CAP", stat.note(), stat.section() + " 应记录段预算裁剪原因");
            assertTrue(stat.rawChars() > stat.includedChars());
        }
        assertEquals(5, result.trims().size());
        assertTrue(result.trims().stream().allMatch(trim -> "SECTION_BUDGET_CAP".equals(trim.reason())));
    }

    @Test
    void budgetNeverExceededAcrossTotalBudgets() {
        for (int total : new int[]{32, 64, 200, 600, 1500, 12_000}) {
            ContextProperties properties = new ContextProperties();
            properties.setTotalBudgetChars(total);
            StudioContextAssembler assembler = assembler(properties);
            ContextAssemblyResult result = assembler.assemble(ContextTestFixtures.richRequest());
            assertEquals(result, assembler.assemble(ContextTestFixtures.richRequest()), "总预算 " + total + " 必须确定");
            assertTrue(result.withinBudget(), "总预算 " + total + " 被超出: " + result.totalChars());
            assertTrue(result.totalChars() <= total);
            assertTrue(result.promptFragment().length() <= total);
            assertEquals((result.totalChars() + 3) / 4, result.estimatedTokens());
        }
    }

    @Test
    void emptyRequestSkipsRetrievalSectionsGracefully() {
        StudioContextAssembler assembler = assembler(new ContextProperties());
        ContextAssemblyResult result = assembler.assemble(ContextAssemblyRequest.query(""));
        assertEquals("", result.catalogDetail());
        assertEquals("", result.blockSummary());
        assertEquals(0, result.stat(ContextAssemblyResult.Section.CATALOG_DETAIL).rawChars());
        assertEquals(0, result.stat(ContextAssemblyResult.Section.BLOCK_SUMMARY).rawChars());
        assertFalse(result.stat(ContextAssemblyResult.Section.CATALOG_DETAIL).trimmed());
        assertFalse(result.stat(ContextAssemblyResult.Section.BLOCK_SUMMARY).trimmed());
        assertTrue(result.catalogIndex().contains("Catalog 紧凑索引"));
        assertTrue(result.designSystem().contains("设计系统"));
        assertTrue(result.pageSummary().contains("无可用节点数据"));
        assertTrue(result.withinBudget());
    }

    @Test
    void groupsAndBlockCategoryParticipateInRetrieval() {
        StudioContextAssembler assembler = assembler(new ContextProperties());
        ContextAssemblyRequest request = new ContextAssemblyRequest("", List.of("form"), "auth",
                ContextTestFixtures.pageContentJson(), List.of(), "");
        ContextAssemblyResult result = assembler.assemble(request);
        assertTrue(result.catalogDetail().contains("### select"), result.catalogDetail());
        assertTrue(result.blockSummary().contains("block-login-card"), result.blockSummary());
        assertTrue(result.withinBudget());
        // 再次装配一致
        assertEquals(result, assembler.assemble(request));
    }
}
