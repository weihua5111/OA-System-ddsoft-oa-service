package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.infrastructure.persistence.FePartnerPO;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartner 领域实体 ↔ 持久化对象转换器（契约 00 卷：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 *
 * <p>日期口径在边界上显式转换：契约规定日期 yyyy-MM-dd、时间戳 yyyy-MM-dd HH:mm:ss，
 * 领域实体用 String 承接（对外形状不依赖 Jackson 全局日期配置），PO 用 LocalDate/LocalDateTime
 * 落库（date/timestamp 列可索引可排序）。格式非法在这里就报中文业务异常，
 * 不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FePartnerConverter() {
    }

    public static FePartner toDomain(FePartnerPO po) {
        if (po == null) {
            return null;
        }
        FePartner entity = new FePartner();
        entity.setId(po.getId());
        entity.setPartnerNo(po.getPartnerNo());
        entity.setName(po.getName());
        entity.setShortName(po.getShortName());
        entity.setCreditCode(po.getCreditCode());
        entity.setLegalPerson(po.getLegalPerson());
        entity.setRegisterCapital(po.getRegisterCapital());
        entity.setEstablishDate(po.getEstablishDate() == null ? null : po.getEstablishDate().format(DATE));
        entity.setIndustry(po.getIndustry());
        entity.setScale(po.getScale());
        entity.setProvince(po.getProvince());
        entity.setCity(po.getCity());
        entity.setAddress(po.getAddress());
        entity.setWebsite(po.getWebsite());
        entity.setStatus(po.getStatus());
        entity.setSource(po.getSource());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setRoles(po.getRoles());
        entity.setTagIds(po.getTagIds());
        entity.setCategoryIds(po.getCategoryIds());
        entity.setLastFollowTime(po.getLastFollowTime() == null ? null : po.getLastFollowTime().format(DATETIME));
        entity.setAnnualAmount(po.getAnnualAmount());
        entity.setRiskScore(po.getRiskScore());
        entity.setBankAccount(po.getBankAccount());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerPO toPO(FePartner entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPO po = new FePartnerPO();
        po.setId(entity.getId());
        po.setPartnerNo(entity.getPartnerNo());
        po.setName(entity.getName());
        po.setShortName(entity.getShortName());
        po.setCreditCode(entity.getCreditCode());
        po.setLegalPerson(entity.getLegalPerson());
        po.setRegisterCapital(entity.getRegisterCapital());
        po.setEstablishDate(parseDate(entity.getEstablishDate()));
        po.setIndustry(entity.getIndustry());
        po.setScale(entity.getScale());
        po.setProvince(entity.getProvince());
        po.setCity(entity.getCity());
        po.setAddress(entity.getAddress());
        po.setWebsite(entity.getWebsite());
        po.setStatus(entity.getStatus());
        po.setSource(entity.getSource());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setRoles(entity.getRoles());
        po.setTagIds(entity.getTagIds());
        po.setCategoryIds(entity.getCategoryIds());
        po.setLastFollowTime(parseDateTime(entity.getLastFollowTime()));
        po.setAnnualAmount(entity.getAnnualAmount());
        po.setRiskScore(entity.getRiskScore());
        po.setBankAccount(entity.getBankAccount());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    /** yyyy-MM-dd → LocalDate；空返回 null，非法报中文业务异常 */
    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException("成立日期格式不正确，应为 yyyy-MM-dd");
        }
    }

    /** yyyy-MM-dd HH:mm:ss → LocalDateTime；空返回 null，非法报中文业务异常 */
    private static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            throw new ServiceException("最后跟进时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }
}