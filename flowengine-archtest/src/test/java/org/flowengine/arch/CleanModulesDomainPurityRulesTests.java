package org.flowengine.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * R1/R2 领域层纯度门禁:domain 包名干净的 6 个域
 * (home / configuration / note / notice / formanalysis / oaproject)。
 *
 * <p>这 6 个域的 domain 代码集中在 {@code org.flowengine.<domain>.domain..} 单一子树,
 * 用 {@code ..domain..} 子串可精准锁定,不会误伤共享 {@code org.flowengine.domain} 模块
 * (该模块因历史债仍带 5 个 PO,不能纳入本批强校验)。
 *
 * <p>pattern-B 域(carousel / report / topology)的 domain 类散落在共享
 * {@code org.flowengine.domain.model.<domain>..},若按 {@code ..domain..} 扫描会误伤共享域,
 * 留待该共享域解耦后单独处理,本次不纳入。
 *
 * <p>注:R3(领域层不依赖 MyBatis-Plus)未纳入本批 —— 个别域的 domain 仍合法使用
 * {@code com.baomidou.mybatisplus.core.metadata.IPage} 等类型,需先厘清再开,避免误红。
 */
class CleanModulesDomainPurityRulesTests {

    private static JavaClasses importAll(String... packages) {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(packages);
    }

    private static final JavaClasses HOME = importAll("org.flowengine.home..");
    private static final JavaClasses CONFIGURATION = importAll("org.flowengine.configuration..");
    // 20261115：newscollect 域（flowengine-newscollect-*）已随内容域去重整体删除（三前端零调用），
    // NEWCOLLECT 扫面与对应测试方法一并移除。
    private static final JavaClasses NOTE = importAll("org.flowengine.note..");
    private static final JavaClasses NOTICE = importAll("org.flowengine.notice..");
    private static final JavaClasses FORMANALYSIS = importAll("org.flowengine.formanalysis..");
    private static final JavaClasses OAPROJECT = importAll("org.flowengine.oaproject..");

    /**
     * reservation 域:domain / infrastructure / application / api 四模块同根于
     * {@code org.flowengine.reservation..},domain 包名干净(实体为纯 POJO、
     * 持久化对象为 *PO 落在 infrastructure、仓储实现在 infrastructure.repository.impl),
     * 故 R1/R2/R3 三条都能开。
     */
    private static final JavaClasses RESERVATION = importAll("org.flowengine.reservation..");

    /**
     * 20261026-chenweihua：crm 域与 reservation/okr 同布局 ——
     * domain 包名干净(实体为纯 POJO、持久化对象为 *PO 落在 infrastructure、
     * 仓储实现在 infrastructure.repository.impl),故 R1/R2/R3 三条都能开。
     */
    private static final JavaClasses CRM = importAll("org.flowengine.crm..");

    /**
     * 20261115-chenweihua：partner 域与 crm 同布局 ——
     * domain 包名干净(实体为纯 POJO、持久化对象为 *PO 落在 infrastructure、
     * 仓储实现在 infrastructure.repository.impl),故 R1/R2/R3 三条都能开。
     */
    private static final JavaClasses PARTNER = importAll("org.flowengine.partner..");

    @Test
    @Tag("dev")
    @Tag("ci")
    void home_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(HOME);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void home_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(HOME);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void configuration_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(CONFIGURATION);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void configuration_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(CONFIGURATION);
    }

    // 20261115：newscollect 域 R1/R2 测试已随 flowengine-newscollect-* 模块整体删除一并移除。

    @Test
    @Tag("dev")
    @Tag("ci")
    void note_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(NOTE);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void note_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(NOTE);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void notice_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(NOTICE);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void notice_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(NOTICE);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void formanalysis_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(FORMANALYSIS);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void formanalysis_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(FORMANALYSIS);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void oaproject_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(OAPROJECT);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void oaproject_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(OAPROJECT);
    }

    // reservation 域 20261009 完成领域纯度重构:
    // 52 个实体摘除 @TableName/@TableId/@TableField/@TableLogic,迁到 infrastructure.persistence.*PO,
    // 仓储接口的 IPage 签名改为领域自有的 PageResult,仓储实现包由 ..domain.repository.impl
    // 迁到 ..infrastructure.repository.impl。三条规则实测全绿,故一并开启(R3 在本批中仅 reservation 可开)。
    @Test
    @Tag("dev")
    @Tag("ci")
    void reservation_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(RESERVATION);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void reservation_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(RESERVATION);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void reservation_domain_should_not_depend_on_mybatis_plus() {
        RulesCatalog.domainShallNotDependOnMybatisPlus().check(RESERVATION);
    }

    // crm 域 20261026 建域起即按规范分层:实体为纯 POJO、*PO 落在 infrastructure、
    // 领域层零 MyBatis-Plus 依赖。三条规则建域即开,不做事后整改。
    @Test
    @Tag("dev")
    @Tag("ci")
    void crm_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(CRM);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void crm_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(CRM);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void crm_domain_should_not_depend_on_mybatis_plus() {
        RulesCatalog.domainShallNotDependOnMybatisPlus().check(CRM);
    }

    // partner 域 20261115 建域起即按规范分层:实体为纯 POJO、*PO 落在 infrastructure、
    // 领域层零 MyBatis-Plus 依赖。三条规则建域即开,不做事后整改。
    @Test
    @Tag("dev")
    @Tag("ci")
    void partner_domain_should_not_contain_Mapper_types() {
        RulesCatalog.domainShallNotContainMapper().check(PARTNER);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void partner_domain_should_not_contain_PO_types() {
        RulesCatalog.domainShallNotContainPO().check(PARTNER);
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    void partner_domain_should_not_depend_on_mybatis_plus() {
        RulesCatalog.domainShallNotDependOnMybatisPlus().check(PARTNER);
    }
}
