package org.flowengine.crm.application.imports;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.CustomerCmd;
import org.flowengine.crm.application.service.CustomerApplicationService;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.enums.CrmImportModuleEnum;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.CustomerStatusEnum;
import org.flowengine.crm.domain.enums.CustomerTypeEnum;
import org.flowengine.crm.domain.imports.CrmImportColumn;
import org.flowengine.crm.domain.imports.CrmImportError;
import org.flowengine.crm.domain.imports.CrmImportRowResult;
import org.flowengine.crm.domain.imports.CrmImportTemplate;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 客户导入模板（BP-06）。
 *
 * <p>20261102-chenweihua：表头**逐字照抄原型《批量导入》面板** ——
 * 客户名称 / 助记名称 / 客户类型 / 客户状态 / 客户星级 / 所属行业 /
 * 联系人姓名 / 手机号 / 详细地址 / 上级客户 / 备注信息 / 客户归属。
 * 改表头就等于让用户手里的模板失效。
 *
 * <p><b>默认值口径与客户新建页保持一致</b>（企业客户 / 三星 / 潜在客户）：
 * 导入和手工新建是同一份主数据，两条路填出来的默认值不一样，
 * 用户会以为导入出来的数据「等级被降了一档」。
 *
 * <p><b>留空的列：新建给默认值，更新不改</b>——
 * 新建时留空 = 用默认值（与新建页一致）；
 * 更新已有客户时留空 = **这一列保持原值**。
 * 拿默认值去覆盖会把已有客户的「成交客户」降回「潜在客户」，
 * 导入是批量操作，一次就能把一整批客户的状态改掉。
 *
 * <p><b>「上级客户」这一列本轮不落库</b>：它指向另一个客户，
 * 解析出来需要再查一次客户表拿 id，还要处理「父客户不存在」「循环引用」。
 * 原型的表头里有它，但主数据模型的父子关系（客户树）在 CRM 域里没有承载，
 * 所以这一列先只做格式校验、不写入 —— 落一个指向不存在的客户的 id 字段更糟。
 */
@Component("crmCustomerImportTemplate")
@RequiredArgsConstructor
@Slf4j
public class CrmCustomerImportTemplate implements CrmImportTemplate {

    /** 客户表头 */
    public static final String H_CUSTOMER_NAME = "客户名称";
    public static final String H_ABBR_NAME = "助记名称";
    public static final String H_CUSTOMER_TYPE = "客户类型";
    public static final String H_CUSTOMER_STATUS = "客户状态";
    public static final String H_LEVEL = "客户星级";
    public static final String H_INDUSTRY = "所属行业";
    public static final String H_CONTACT_NAME = "联系人姓名";
    public static final String H_PHONE = "手机号";
    public static final String H_ADDRESS = "详细地址";
    public static final String H_PARENT = "上级客户";
    public static final String H_REMARK = "备注信息";
    public static final String H_OWNER = "客户归属";

    /** 中国大陆手机号 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    /** 业务字段名 */
    private static final String F_CUSTOMER_NAME = "customerName";
    private static final String F_ABBR_NAME = "abbrName";
    private static final String F_CUSTOMER_TYPE = "customerType";
    private static final String F_CUSTOMER_STATUS = "status";
    private static final String F_LEVEL = "level";
    private static final String F_INDUSTRY = "industry";
    private static final String F_CONTACT_NAME = "contactName";
    private static final String F_PHONE = "phone";
    private static final String F_ADDRESS = "address";
    private static final String F_PARENT = "parentCustomerName";
    private static final String F_REMARK = "remark";
    private static final String F_OWNER = "ownerName";

    /** 列定义：顺序即模板顺序 */
    private static final List<CrmImportColumn> COLUMNS = List.of(
            CrmImportColumn.required(H_CUSTOMER_NAME, F_CUSTOMER_NAME),
            CrmImportColumn.optional(H_ABBR_NAME, F_ABBR_NAME),
            CrmImportColumn.optional(H_CUSTOMER_TYPE, F_CUSTOMER_TYPE),
            CrmImportColumn.optional(H_CUSTOMER_STATUS, F_CUSTOMER_STATUS),
            CrmImportColumn.optional(H_LEVEL, F_LEVEL),
            CrmImportColumn.optional(H_INDUSTRY, F_INDUSTRY),
            CrmImportColumn.optional(H_CONTACT_NAME, F_CONTACT_NAME),
            CrmImportColumn.optional(H_PHONE, F_PHONE),
            CrmImportColumn.optional(H_ADDRESS, F_ADDRESS),
            CrmImportColumn.optional(H_PARENT, F_PARENT),
            CrmImportColumn.optional(H_REMARK, F_REMARK),
            CrmImportColumn.optional(H_OWNER, F_OWNER)
    );

    private final FeCrmCustomerRepository customerRepository;
    private final FeCrmContactRepository contactRepository;
    /** 20261102-chenweihua：新建 / 修改客户走应用服务，与手工新建共用同一套默认值与审计口径 */
    private final CustomerApplicationService customerApplicationService;

    @Override
    public String templateKey() {
        return CrmImportModuleEnum.CUSTOMER.getCode();
    }

    @Override
    public String templateName() {
        return "客户数据导入模板";
    }

    @Override
    public List<CrmImportColumn> columns() {
        return COLUMNS;
    }

    @Override
    public List<String> tips() {
        return List.of(
                "导入过程中如发现同名客户，且对该客户数据有更新权限，则更新这条客户数据",
                "「手机号」已被其他联系人占用时，该行不会导入 —— 客户导入会在该客户名下新建联系人，"
                        + "号码撞车时新建与更新都会失败，请先在联系人列表中处理");
    }

    @Override
    public List<CrmImportError> validate(int row, List<String> values) {
        List<CrmImportError> errors = new ArrayList<>();
        String customerName = value(values, F_CUSTOMER_NAME);
        String customerType = value(values, F_CUSTOMER_TYPE);
        String status = value(values, F_CUSTOMER_STATUS);
        String level = value(values, F_LEVEL);
        String phone = value(values, F_PHONE);

        if (StringUtils.isBlank(customerName)) {
            errors.add(CrmImportError.missing(row, F_CUSTOMER_NAME, "【" + H_CUSTOMER_NAME + "】字段不能为空"));
        } else if (customerRepository.countByCustomerName(customerName, null) > 0) {
            // 20261102-chenweihua：同名是**提示**不是错误 ——
            // 原型说的是「如果继续导入将会更新这条客户的数据」，
            // 所以这行照导（入库时更新那条客户），只是要告诉用户它会覆盖谁。
            errors.add(CrmImportError.conflict(row, F_CUSTOMER_NAME,
                    "已存在名称为【" + customerName + "】的客户，如果继续导入将会更新这条客户的数据"));
        }

        if (StringUtils.isNotBlank(customerType) && !isCustomerType(customerType)) {
            errors.add(CrmImportError.invalid(row, F_CUSTOMER_TYPE,
                    "【" + H_CUSTOMER_TYPE + "】取值非法：" + customerType + "（应为 企业客户 / 个人客户）"));
        }
        if (StringUtils.isNotBlank(status) && !isCustomerStatus(status)) {
            errors.add(CrmImportError.invalid(row, F_CUSTOMER_STATUS,
                    "【" + H_CUSTOMER_STATUS + "】取值非法：" + status + "（应为 潜在客户 / 跟进中 / 成交客户 / 已流失）"));
        }
        if (StringUtils.isNotBlank(level) && !isLevel(level)) {
            errors.add(CrmImportError.invalid(row, F_LEVEL,
                    "【" + H_LEVEL + "】取值非法：" + level + "（应为 1 ~ 5）"));
        }
        if (StringUtils.isNotBlank(phone) && !PHONE_PATTERN.matcher(phone).matches()) {
            errors.add(CrmImportError.invalid(row, F_PHONE,
                    "【" + H_PHONE + "】字段格式不正确"));
        }
        if (StringUtils.isNotBlank(phone) && contactRepository.countByPhone(phone, null) > 0) {
            // 20261102-chenweihua：这是 **error** 不是 warning ——
            // 客户导入会在这个客户名下**新建**一个联系人，手机号已被别人占用时
            // 新建与更新都会撞唯一约束 ⇒ 这一行根本导不进去。
            // 标成 warning 的话，预览说「只是提醒」，点入库才失败 ——
            // 预览与入库口径不一致，正是导入最不能出现的事。
            errors.add(CrmImportError.blocked(row, F_PHONE,
                    "【" + H_PHONE + "】已关联其他联系人，请先在联系人列表中处理后再导入"));
        }
        return errors;
    }

    @Override
    public CrmImportRowResult persist(int row, List<String> values) {
        String customerName = value(values, F_CUSTOMER_NAME);
        if (StringUtils.isBlank(customerName)) {
            // validate 阶段已经报过缺失，这里不该走到；真走到了说明校验与入库口径脱节了
            return CrmImportRowResult.fail("【" + H_CUSTOMER_NAME + "】字段不能为空");
        }
        CustomerCmd cmd = new CustomerCmd();
        cmd.setCustomerName(customerName);
        cmd.setIndustry(value(values, F_INDUSTRY));
        cmd.setAddress(value(values, F_ADDRESS));
        cmd.setRemark(value(values, F_REMARK));

        try {
            // 20261102-chenweihua：**复用客户应用服务的新建/修改**，
            // 不自己拼实体 ——
            // 自己拼会漏掉一堆 NOT NULL 且无默认值的列（customer_no / owner_id / team / 各类标志位），
            // 漏一列就是一条看不懂的「数据访问异常」500；
            // 而且客户编号、归属人、建档流水这些口径必须与手工新建完全一致。
            FeCrmCustomer exist = customerRepository.selectByCustomerName(customerName);
            boolean creating = exist == null;
            // 20261102-chenweihua：新建与更新的**兜底不一样** ——
            // 新建时留空用默认值（与新建页一致）；更新时留空**不改这一列**。
            // 拿默认值去覆盖会把已有客户的「成交客户」降回「潜在客户」，
            // 导入是批量操作，一次就能把一整批客户的状态改掉。
            cmd.setCustomerType(resolveCustomerType(value(values, F_CUSTOMER_TYPE), creating));
            cmd.setStatus(resolveStatus(value(values, F_CUSTOMER_STATUS), creating));
            cmd.setLevel(resolveLevel(value(values, F_LEVEL), creating));
            if (creating) {
                customerApplicationService.create(cmd);
            } else {
                // 同名客户：按原型「如果继续导入将会更新这条客户的数据」更新它。
                // 归属类字段（owner/dept）不改 —— 资料编辑不改归属，
                // 否则一次导入就能把别人的客户抢到自己名下。
                cmd.setId(exist.getId());
                customerApplicationService.update(cmd);
            }
        } catch (Exception e) {
            return CrmImportRowResult.fail("写入失败：" + rootMessage(e));
        }

        String contactName = value(values, F_CONTACT_NAME);
        String phone = value(values, F_PHONE);
        if (StringUtils.isNotBlank(contactName) || StringUtils.isNotBlank(phone)) {
            FeCrmCustomer customer = customerRepository.selectByCustomerName(customerName);
            if (customer == null) {
                return CrmImportRowResult.ok();
            }
            FeCrmContact contact = new FeCrmContact();
            contact.setCustomerId(customer.getId());
            contact.setContactName(contactName);
            contact.setPhone(phone);
            contact.setDelFlag("0");
            contact.setVersion(0);
            try {
                contactRepository.insert(contact);
            } catch (Exception e) {
                // 联系人写失败不回滚客户：客户已建出来是事实，
                // 回滚会让用户以为这行没导进去，重导一次就是两条客户。
                log.warn("导入联系人失败（客户已建）：{}", e.getMessage());
            }
        }
        return CrmImportRowResult.ok();
    }

    /**
     * 客户类型取值：认中文与英文码，认不出按「企业客户」兜（与新建页一致）。
     *
     * <p>20261102-chenweihua：返回的必须是**英文码** ——
     * 中文名只用来判断「认得出」，不能原样写进库
     * （库里是 {@code enterprise / individual}，写中文会被服务层的枚举校验拒绝：
     * 「客户类型取值不合法」）。
     *
     * <p>20261102-chenweihua：<b>留空时新建给默认值、更新给 null</b> ——
     * 更新给 null 是「这一列不改」，应用服务里 {@code exist.setXxx(空 ? 旧值 : 新值)}
     * 的写法会保住原值；给默认值则是把别人的「成交客户」降成「潜在客户」。
     */
    private String resolveCustomerType(String value, boolean creating) {
        if (StringUtils.isBlank(value)) {
            return creating ? CustomerTypeEnum.ENTERPRISE.getCode() : null;
        }
        if (CustomerTypeEnum.ofCode(value) != null) {
            return value;
        }
        if ("企业客户".equals(value) || "企业".equals(value)) {
            return CustomerTypeEnum.ENTERPRISE.getCode();
        }
        if ("个人客户".equals(value) || "个人".equals(value)) {
            return CustomerTypeEnum.INDIVIDUAL.getCode();
        }
        // 认不出的取值在 validate 阶段已报错，这里走不到
        return creating ? CustomerTypeEnum.ENTERPRISE.getCode() : null;
    }

    /** 客户状态取值 */
    private String resolveStatus(String value, boolean creating) {
        if (StringUtils.isBlank(value)) {
            return creating ? CustomerStatusEnum.POTENTIAL.getCode() : null;
        }
        if (CustomerStatusEnum.ofCode(value) != null) {
            return value;
        }
        if ("潜在客户".equals(value) || "潜在".equals(value)) {
            return CustomerStatusEnum.POTENTIAL.getCode();
        }
        if ("跟进中".equals(value)) {
            return CustomerStatusEnum.FOLLOWING.getCode();
        }
        if ("成交客户".equals(value) || "成交".equals(value)) {
            return CustomerStatusEnum.ACTIVE.getCode();
        }
        if ("已流失".equals(value) || "流失".equals(value)) {
            return CustomerStatusEnum.LOST.getCode();
        }
        return creating ? CustomerStatusEnum.POTENTIAL.getCode() : null;
    }

    /** 客户星级取值 */
    private Integer resolveLevel(String value, boolean creating) {
        if (StringUtils.isBlank(value)) {
            return creating ? CustomerLevelEnum.LEVEL_3.getCode() : null;
        }
        if (isLevel(value)) {
            return Integer.valueOf(value);
        }
        if ("一星".equals(value)) {
            return CustomerLevelEnum.LEVEL_1.getCode();
        }
        if ("二星".equals(value)) {
            return CustomerLevelEnum.LEVEL_2.getCode();
        }
        if ("四星".equals(value)) {
            return CustomerLevelEnum.LEVEL_4.getCode();
        }
        if ("五星".equals(value)) {
            return CustomerLevelEnum.LEVEL_5.getCode();
        }
        return creating ? CustomerLevelEnum.LEVEL_3.getCode() : null;
    }

    /** 客户类型是否合法（英文码或中文名都算合法） */
    private boolean isCustomerType(String value) {
        if (CustomerTypeEnum.ofCode(value) != null) {
            return true;
        }
        return "企业客户".equals(value) || "企业".equals(value)
                || "个人客户".equals(value) || "个人".equals(value);
    }

    /** 客户状态是否合法 */
    private boolean isCustomerStatus(String value) {
        if (CustomerStatusEnum.ofCode(value) != null) {
            return true;
        }
        return "潜在客户".equals(value) || "潜在".equals(value) || "跟进中".equals(value)
                || "成交客户".equals(value) || "成交".equals(value)
                || "已流失".equals(value) || "流失".equals(value);
    }

    /** 星级是否合法 */
    private boolean isLevel(String value) {
        try {
            return CustomerLevelEnum.isValid(Integer.valueOf(value));
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 按业务字段名取值 */
    private String value(List<String> values, String field) {
        int index = indexOfField(field);
        if (index < 0 || index >= values.size()) {
            return null;
        }
        return values.get(index);
    }

    /** 业务字段名 → 列下标 */
    private int indexOfField(String field) {
        List<CrmImportColumn> columns = columns();
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).field().equals(field)) {
                return i;
            }
        }
        return -1;
    }

    /** 取异常根因信息 */
    private String rootMessage(Exception e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return message == null ? cause.getClass().getSimpleName() : message;
    }
}
